package com.example.club.service;

import com.example.club.common.ApiException;
import com.example.club.dto.ApplicationHistoryView;
import com.example.club.dto.AttachmentFile;
import com.example.club.dto.CreateApplicationRequest;
import com.example.club.dto.PageResult;
import com.example.club.dto.ReviewRequest;
import com.example.club.entity.Application;
import com.example.club.entity.ApplicationHistory;
import com.example.club.entity.ApplicationStatus;
import com.example.club.entity.Role;
import com.example.club.entity.User;
import com.example.club.mapper.ApplicationHistoryMapper;
import com.example.club.mapper.ApplicationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 申请提交与两级审批的业务逻辑，所有状态变化同时写入 application_history。
 *
 * <pre>
 * STUDENT      学生        提交 / 修改 / 撤回自己的申请，查看进度与意见
 * CLUB_LEADER  社团负责人  查看本社团待初审申请，通过或退回
 * TEACHER      团委老师    查看社团初审通过的申请，通过或驳回
 * ADMIN        管理员      看板、异议处理、用户与社团管理
 * </pre>
 */
@Service
public class ApplicationService {

    private static final int ALL_STATUS = -1;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_REASON_LENGTH = 500;
    private static final BigDecimal MAX_BUDGET = new BigDecimal("9999999.99");

    private final UserGuard userGuard;
    private final ApplicationMapper applicationMapper;
    private final ApplicationHistoryMapper historyMapper;
    private final AttachmentService attachmentService;
    private final MessageService messageService;

    public ApplicationService(UserGuard userGuard,
                              ApplicationMapper applicationMapper,
                              ApplicationHistoryMapper historyMapper,
                              AttachmentService attachmentService,
                              MessageService messageService) {
        this.userGuard = userGuard;
        this.applicationMapper = applicationMapper;
        this.historyMapper = historyMapper;
        this.attachmentService = attachmentService;
        this.messageService = messageService;
    }

    // ------------------------------------------------------------------
    // 登录态：极简演示用 X-User-Id 请求头，不做 JWT/Session
    // ------------------------------------------------------------------
    public User requireUser(String rawUserId) {
        return userGuard.requireUser(rawUserId);
    }

    // ------------------------------------------------------------------
    // 学生：分页查看自己的申请
    // ------------------------------------------------------------------
    public PageResult<Application> mine(String rawUserId, Integer page, Integer size,
                                        Integer status, String keyword) {
        User student = requireUser(rawUserId);
        requireRole(student, Role.STUDENT);

        int currentPage = normalizePage(page);
        int pageSize = normalizeSize(size);
        int statusFilter = normalizeStatus(status);
        String kw = normalizeKeyword(keyword);

        long total = applicationMapper.countByStudent(student.getId(), statusFilter, kw);
        List<Application> list = applicationMapper.findPageByStudent(
                student.getId(), statusFilter, kw, (currentPage - 1) * pageSize, pageSize);
        return new PageResult<>(list, total, currentPage, pageSize);
    }

    // ------------------------------------------------------------------
    // 学生：提交申请，落到自己所属社团，状态 0 待社团初审
    // ------------------------------------------------------------------
    @Transactional
    public Application create(String rawUserId, CreateApplicationRequest request) {
        User student = requireUser(rawUserId);
        requireRole(student, Role.STUDENT);
        Long clubId = requireClub(student);
        ActivityForm form = validateForm(request);

        Application application = new Application();
        application.setStudentId(student.getId());
        application.setClubId(clubId);
        application.setActivityName(form.activityName());
        application.setLocation(form.location());
        application.setBudget(form.budget());
        application.setReason(form.reason());
        application.setAttachmentPath(form.attachmentPath());
        application.setStatus(ApplicationStatus.PENDING_CLUB.getCode());
        application.setRejectReason(null);

        applicationMapper.insert(application);
        record(application, "SUBMIT", null, ApplicationStatus.PENDING_CLUB.getCode(), student, null);
        messageService.notifyClubLeaders(application, student.getRealName());
        return applicationMapper.findById(application.getId());
    }

    // ------------------------------------------------------------------
    // 学生：修改被退回 / 已撤回的申请并重新提交，回到社团初审
    // ------------------------------------------------------------------
    @Transactional
    public Application update(String rawUserId, Long id, CreateApplicationRequest request) {
        User student = requireUser(rawUserId);
        requireRole(student, Role.STUDENT);
        Application application = requireOwnedApplication(student, id);
        ActivityForm form = validateForm(request);

        if (!isEditable(application.getStatus())) {
            throw new ApiException(409, "只有被退回或已撤回的申请才能修改，当前状态不需要修改");
        }
        int previousStatus = application.getStatus();

        int updated = applicationMapper.updateContent(
                application.getId(), student.getId(), form.activityName(), form.location(),
                form.budget(), form.reason(), form.attachmentPath());
        if (updated == 0) {
            throw new ApiException(409, "申请状态已变化，请刷新后重试");
        }
        record(application, "RESUBMIT", previousStatus,
                ApplicationStatus.PENDING_CLUB.getCode(), student, "修改活动内容后重新提交");
        return applicationMapper.findById(id);
    }

    // ------------------------------------------------------------------
    // 学生：上传附件（pdf / jpg / jpeg / png / webp，≤10MB）
    // ------------------------------------------------------------------
    public String uploadAttachment(String rawUserId, MultipartFile file) {
        User student = requireUser(rawUserId);
        requireRole(student, Role.STUDENT);
        return attachmentService.save(file);
    }

    // ------------------------------------------------------------------
    // 下载附件：学生本人、本社团负责人、团委老师、管理员可下载
    // ------------------------------------------------------------------
    public AttachmentFile attachment(String rawUserId, Long id) {
        User user = requireUser(rawUserId);
        Application application = requireApplication(id);
        if (!canViewApplication(user, application)) {
            throw new ApiException(403, "无权查看该附件");
        }
        String relativePath = application.getAttachmentPath();
        if (relativePath == null || relativePath.isBlank()) {
            throw new ApiException(404, "该申请没有附件");
        }
        Path path = attachmentService.resolve(relativePath);
        if (!Files.isRegularFile(path)) {
            throw new ApiException(404, "附件文件不存在");
        }
        String filename = "attachment." + attachmentService.extension(relativePath);
        return new AttachmentFile(path, attachmentService.contentType(relativePath), filename);
    }

    // ------------------------------------------------------------------
    // 学生：撤回待审批的申请
    // ------------------------------------------------------------------
    @Transactional
    public Application withdraw(String rawUserId, Long id) {
        User student = requireUser(rawUserId);
        requireRole(student, Role.STUDENT);
        Application application = requireOwnedApplication(student, id);

        int status = application.getStatus();
        if (status != ApplicationStatus.PENDING_CLUB.getCode()
                && status != ApplicationStatus.PENDING_TEACHER.getCode()) {
            throw new ApiException(409, "只有审批中的申请才能撤回");
        }

        int updated = applicationMapper.withdraw(application.getId(), student.getId());
        if (updated == 0) {
            throw new ApiException(409, "申请状态已变化，请刷新后重试");
        }
        record(application, "WITHDRAW", status, ApplicationStatus.WITHDRAWN.getCode(), student, null);
        return applicationMapper.findById(id);
    }

    // ------------------------------------------------------------------
    // 社团负责人：本社团待初审列表
    // ------------------------------------------------------------------
    public List<Application> clubPending(String rawUserId) {
        User leader = requireUser(rawUserId);
        requireRole(leader, Role.CLUB_LEADER);
        return applicationMapper.findPendingByClub(requireClub(leader));
    }

    // ------------------------------------------------------------------
    // 社团负责人：初审。通过 -> 1 待团委审批，退回 -> 3 社团退回
    // ------------------------------------------------------------------
    @Transactional
    public Application clubReview(String rawUserId, Long id, ReviewRequest request) {
        User leader = requireUser(rawUserId);
        requireRole(leader, Role.CLUB_LEADER);
        Long clubId = requireClub(leader);
        ReviewDecision decision = validateReview(request);

        Application application = requireApplication(id);
        if (!clubId.equals(application.getClubId())) {
            throw new ApiException(403, "只能初审本社团的申请");
        }
        if (application.getStatus() != ApplicationStatus.PENDING_CLUB.getCode()) {
            throw new ApiException(409, "该申请不在社团初审阶段，请刷新后重试");
        }

        int nextStatus = decision.approved()
                ? ApplicationStatus.PENDING_TEACHER.getCode()
                : ApplicationStatus.CLUB_REJECTED.getCode();
        changeStatus(application, nextStatus, decision.reason());
        record(application,
                decision.approved() ? "CLUB_APPROVE" : "CLUB_REJECT",
                ApplicationStatus.PENDING_CLUB.getCode(),
                nextStatus,
                leader,
                decision.reason());

        if (decision.approved()) {
            messageService.notifyTeachers(leader.getRealName() + "已初审通过「"
                    + application.getActivityName() + "」，请复审。");
        } else {
            messageService.notifyStudent(application.getStudentId(), "你的活动申请「"
                    + application.getActivityName() + "」被社团退回，原因："
                    + decision.reason() + "。");
        }
        return applicationMapper.findById(id);
    }

    // ------------------------------------------------------------------
    // 团委老师：待审批列表（只包含社团初审通过的申请）
    // ------------------------------------------------------------------
    public List<Application> pending(String rawUserId) {
        User teacher = requireUser(rawUserId);
        requireRole(teacher, Role.TEACHER);
        return applicationMapper.findPendingForTeacher();
    }

    // ------------------------------------------------------------------
    // 团委老师：终审。通过 -> 2 已通过，驳回 -> 4 团委驳回
    // ------------------------------------------------------------------
    @Transactional
    public Application review(String rawUserId, Long id, ReviewRequest request) {
        User teacher = requireUser(rawUserId);
        requireRole(teacher, Role.TEACHER);
        ReviewDecision decision = validateReview(request);

        Application application = requireApplication(id);
        if (application.getStatus() != ApplicationStatus.PENDING_TEACHER.getCode()) {
            throw new ApiException(409, "该申请不在团委审批阶段，请刷新后重试");
        }

        int nextStatus = decision.approved()
                ? ApplicationStatus.APPROVED.getCode()
                : ApplicationStatus.TEACHER_REJECTED.getCode();
        changeStatus(application, nextStatus, decision.reason());
        record(application,
                decision.approved() ? "TEACHER_APPROVE" : "TEACHER_REJECT",
                ApplicationStatus.PENDING_TEACHER.getCode(),
                nextStatus,
                teacher,
                decision.reason());

        if (decision.approved()) {
            messageService.notifyStudent(application.getStudentId(), "你的活动申请「"
                    + application.getActivityName() + "」已通过团委审批。");
        } else {
            messageService.notifyStudent(application.getStudentId(), "你的活动申请「"
                    + application.getActivityName() + "」被驳回，原因："
                    + decision.reason() + "。");
        }
        return applicationMapper.findById(id);
    }

    // ------------------------------------------------------------------
    // 申请历史：学生本人、团委老师、管理员、本社团负责人可看
    // ------------------------------------------------------------------
    public List<ApplicationHistoryView> history(String rawUserId, Long id) {
        User user = requireUser(rawUserId);
        Application application = requireApplication(id);
        if (!canViewApplication(user, application)) {
            throw new ApiException(403, "无权查看该申请记录");
        }
        return historyMapper.findByApplicationId(id);
    }

    // ------------------------------------------------------------------
    // 私有工具方法
    // ------------------------------------------------------------------
    private void record(Application application, String action, Integer fromStatus,
                        int toStatus, User operator, String note) {
        ApplicationHistory history = new ApplicationHistory();
        history.setApplicationId(application.getId());
        history.setAction(action);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setOperatorId(operator.getId());
        history.setOperatorName(operator.getRealName());
        history.setOperatorRole(operator.getRole());
        history.setNote(note == null || note.isEmpty() ? null : note);
        historyMapper.insert(history);
    }

    /** 历史记录和附件共用同一套可见性：本人 / 本社团负责人 / 团委老师 / 管理员 */
    private boolean canViewApplication(User user, Application application) {
        Role role = Role.fromCode(user.getRole());
        if (role == Role.ADMIN || role == Role.TEACHER) {
            return true;
        }
        if (role == Role.STUDENT) {
            return user.getId().equals(application.getStudentId());
        }
        if (role == Role.CLUB_LEADER) {
            return user.getClubId() != null && user.getClubId().equals(application.getClubId());
        }
        return false;
    }

    private void changeStatus(Application application, int nextStatus, String reason) {
        int updated = applicationMapper.updateStatus(
                application.getId(), application.getStatus(), nextStatus, reason);
        if (updated == 0) {
            throw new ApiException(409, "该申请已被他人处理，请刷新后重试");
        }
    }

    private Application requireApplication(Long id) {
        if (id == null) {
            throw new ApiException(400, "申请 id 不能为空");
        }
        Application application = applicationMapper.findById(id);
        if (application == null) {
            throw new ApiException(404, "申请不存在");
        }
        return application;
    }

    private Application requireOwnedApplication(User student, Long id) {
        Application application = requireApplication(id);
        if (!student.getId().equals(application.getStudentId())) {
            throw new ApiException(403, "只能操作自己的申请");
        }
        return application;
    }

    private Long requireClub(User user) {
        if (user.getClubId() == null) {
            throw new ApiException(403, "当前账号还没有绑定社团，请联系管理员");
        }
        return user.getClubId();
    }

    /** 被退回或已撤回的申请才允许学生改内容并重新提交 */
    private boolean isEditable(int status) {
        return status == ApplicationStatus.CLUB_REJECTED.getCode()
                || status == ApplicationStatus.TEACHER_REJECTED.getCode()
                || status == ApplicationStatus.WITHDRAWN.getCode();
    }

    private ReviewDecision validateReview(ReviewRequest request) {
        if (request == null || request.approved() == null) {
            throw new ApiException(400, "请明确选择通过或退回");
        }
        boolean approved = request.approved();
        String reason = clean(request.reason());
        if (!approved && reason.isEmpty()) {
            throw new ApiException(400, "退回或驳回时必须填写意见");
        }
        if (reason.length() > 255) {
            throw new ApiException(400, "意见不能超过 255 个字符");
        }
        return new ReviewDecision(approved, approved ? null : reason);
    }

    private ActivityForm validateForm(CreateApplicationRequest request) {
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }
        String activityName = clean(request.activityName());
        String location = clean(request.location());
        validateText(activityName, "活动名称", 100);
        validateText(location, "活动场地", 100);

        BigDecimal budget = request.budget();
        if (budget == null) {
            throw new ApiException(400, "请填写活动预算");
        }
        if (budget.signum() < 0) {
            throw new ApiException(400, "活动预算不能为负数");
        }
        if (budget.compareTo(MAX_BUDGET) > 0) {
            throw new ApiException(400, "活动预算不能超过 " + MAX_BUDGET.toPlainString() + " 元");
        }
        budget = budget.setScale(2, RoundingMode.HALF_UP);

        String reason = clean(request.reason());
        if (reason.isEmpty()) {
            throw new ApiException(400, "请填写申请理由");
        }
        if (reason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(400, "申请理由不能超过 " + MAX_REASON_LENGTH + " 个字符");
        }

        String attachmentPath = clean(request.attachmentPath());
        if (!attachmentPath.isEmpty()) {
            // 校验路径格式，并确认文件确实存在，避免前端伪造路径
            attachmentService.requireValid(attachmentPath);
        } else {
            attachmentPath = null;
        }

        return new ActivityForm(activityName, location, budget, reason, attachmentPath);
    }

    private void requireRole(User user, Role requiredRole) {
        userGuard.requireRole(user, requiredRole);
    }

    private void validateText(String value, String fieldName, int maxLength) {
        if (value.isEmpty()) {
            throw new ApiException(400, fieldName + "不能为空");
        }
        if (value.length() > maxLength) {
            throw new ApiException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
    }

    private int normalizePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private int normalizeSize(Integer size) {
        if (size == null) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    /** null 或不合法 -> -1（全部），mapper 用 -1 表示不过滤 */
    private int normalizeStatus(Integer status) {
        if (status == null) {
            return ALL_STATUS;
        }
        if (status < 0 || status > 5) {
            throw new ApiException(400, "状态筛选不合法");
        }
        return status;
    }

    private String normalizeKeyword(String keyword) {
        String kw = clean(keyword);
        return kw.length() > 50 ? kw.substring(0, 50) : kw;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private record ReviewDecision(boolean approved, String reason) {
    }

    private record ActivityForm(String activityName, String location,
                                BigDecimal budget, String reason, String attachmentPath) {
    }
}
