package com.example.club.service;

import com.example.club.common.ApiException;
import com.example.club.common.ExcelExporter;
import com.example.club.dto.AdminClubRequest;
import com.example.club.dto.AdminStats;
import com.example.club.dto.AdminUserRequest;
import com.example.club.dto.AdminUserUpdateRequest;
import com.example.club.dto.ChartStats;
import com.example.club.dto.ClubCount;
import com.example.club.dto.ClubView;
import com.example.club.dto.ExportFile;
import com.example.club.dto.HandleObjectionRequest;
import com.example.club.dto.ObjectionView;
import com.example.club.dto.PageResult;
import com.example.club.dto.PasswordResetRequest;
import com.example.club.dto.StatusCount;
import com.example.club.dto.TrendPoint;
import com.example.club.entity.Application;
import com.example.club.entity.ApplicationHistory;
import com.example.club.entity.ApplicationStatus;
import com.example.club.entity.Club;
import com.example.club.entity.Objection;
import com.example.club.entity.Role;
import com.example.club.entity.User;
import com.example.club.mapper.ApplicationHistoryMapper;
import com.example.club.mapper.ApplicationMapper;
import com.example.club.mapper.ClubMapper;
import com.example.club.mapper.ObjectionMapper;
import com.example.club.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员：申请看板（分页筛选）、公示异议处理、用户管理、社团管理。
 *
 * 用户管理约定：
 * - 账号不能删除，只能停用（enabled = 0）；停用后无法登录，也不能继续调业务接口。
 * - 学生 / 社团负责人可以绑定社团，团委老师和管理员不绑定社团（后端会强制清空）。
 * - 不能停用当前登录的管理员，也不能修改自己的角色，避免把自己锁死。
 * - 负责人角色变化时同步 club.leader_id；社团管理里指定负责人会同时写 user.club_id。
 */
@Service
public class AdminService {

    private static final String USERNAME_PATTERN = "[A-Za-z0-9_]{3,50}";
    private static final int ALL_STATUS = -1;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private static final int OBJECTION_PENDING = 0;
    private static final int OBJECTION_ACCEPTED = 1;
    private static final int OBJECTION_REJECTED = 2;

    private final UserGuard userGuard;
    private final UserMapper userMapper;
    private final ClubMapper clubMapper;
    private final ApplicationMapper applicationMapper;
    private final ApplicationHistoryMapper historyMapper;
    private final ObjectionMapper objectionMapper;

    public AdminService(UserGuard userGuard,
                        UserMapper userMapper,
                        ClubMapper clubMapper,
                        ApplicationMapper applicationMapper,
                        ApplicationHistoryMapper historyMapper,
                        ObjectionMapper objectionMapper) {
        this.userGuard = userGuard;
        this.userMapper = userMapper;
        this.clubMapper = clubMapper;
        this.applicationMapper = applicationMapper;
        this.historyMapper = historyMapper;
        this.objectionMapper = objectionMapper;
    }

    // ------------------------------------------------------------------
    // 申请看板：分页 + 状态/关键词筛选
    // ------------------------------------------------------------------
    public PageResult<Application> listApplications(String rawUserId, Integer page, Integer size,
                                                    Integer status, String keyword) {
        requireAdmin(rawUserId);
        int currentPage = normalizePage(page);
        int pageSize = normalizeSize(size);
        int statusFilter = normalizeStatus(status);
        String kw = normalizeKeyword(keyword);

        long total = applicationMapper.countAllFiltered(statusFilter, kw);
        List<Application> list = applicationMapper.findPageAll(
                statusFilter, kw, (currentPage - 1) * pageSize, pageSize);
        return new PageResult<>(list, total, currentPage, pageSize);
    }

    public AdminStats stats(String rawUserId) {
        requireAdmin(rawUserId);
        return applicationMapper.stats();
    }

    /**
     * 图表数据：状态分布（补齐 6 个状态）、社团分布、近 7 天提交趋势（补齐没有数据的日期）。
     * 只读聚合，不受列表筛选影响。
     */
    public ChartStats charts(String rawUserId) {
        requireAdmin(rawUserId);

        Map<Integer, Long> statusMap = new HashMap<>();
        for (StatusCount item : applicationMapper.countByStatus()) {
            statusMap.put(item.getStatus(), item.getTotal());
        }
        List<StatusCount> byStatus = new ArrayList<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            StatusCount item = new StatusCount();
            item.setStatus(status.getCode());
            item.setTotal(statusMap.getOrDefault(status.getCode(), 0L));
            byStatus.add(item);
        }

        Map<String, Long> trendMap = new HashMap<>();
        for (TrendPoint point : applicationMapper.countTrend()) {
            trendMap.put(point.getDate(), point.getTotal());
        }
        List<TrendPoint> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            TrendPoint point = new TrendPoint();
            point.setDate(date);
            point.setTotal(trendMap.getOrDefault(date, 0L));
            trend.add(point);
        }

        List<ClubCount> byClub = applicationMapper.countByClub();
        return new ChartStats(byStatus, byClub, trend);
    }

    /**
     * 导出申请列表：沿用列表的筛选条件（状态 + 关键词），导出全部匹配行，不分页。
     * format 支持 xlsx（默认）和 csv。
     */
    public ExportFile exportApplications(String rawUserId, String format, Integer status, String keyword) {
        requireAdmin(rawUserId);

        String type = format == null || format.isBlank() ? "xlsx" : format.trim().toLowerCase();
        if (!type.equals("xlsx") && !type.equals("csv")) {
            throw new ApiException(400, "导出格式只支持 xlsx 或 csv");
        }

        int statusFilter = normalizeStatus(status);
        String kw = normalizeKeyword(keyword);
        List<Application> list = applicationMapper.findFiltered(statusFilter, kw);

        List<String> headers = List.of(
                "申请ID", "活动名称", "活动场地", "申请人", "社团",
                "状态", "退回/驳回意见", "提交时间", "更新时间");
        List<List<String>> rows = new ArrayList<>();
        for (Application application : list) {
            rows.add(List.of(
                    String.valueOf(application.getId()),
                    nullToEmpty(application.getActivityName()),
                    nullToEmpty(application.getLocation()),
                    nullToEmpty(application.getStudentName()),
                    nullToEmpty(application.getClubName()),
                    statusLabel(application.getStatus()),
                    nullToEmpty(application.getRejectReason()),
                    formatTime(application.getCreatedAt()),
                    formatTime(application.getUpdatedAt())));
        }

        String stem = "applications-" + LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        if (type.equals("csv")) {
            return new ExportFile(stem + ".csv", "text/csv;charset=UTF-8", toCsv(headers, rows));
        }
        return new ExportFile(stem + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                ExcelExporter.write("申请列表", headers, rows));
    }

    // ------------------------------------------------------------------
    // 公示异议
    // ------------------------------------------------------------------
    public List<ObjectionView> listObjections(String rawUserId) {
        requireAdmin(rawUserId);
        return objectionMapper.findAllViews();
    }

    /**
     * 处理异议：成立 -> 把「已通过（2）」的申请打回「团委驳回（4）」并留痕；
     * 不成立 -> 申请保持原样，继续公示。
     */
    @Transactional
    public ObjectionView handleObjection(String rawUserId, Long objectionId, HandleObjectionRequest request) {
        User admin = requireAdmin(rawUserId);

        if (objectionId == null) {
            throw new ApiException(400, "异议 id 不能为空");
        }
        if (request == null || request.accepted() == null) {
            throw new ApiException(400, "请明确选择异议成立或不成立");
        }

        Objection objection = objectionMapper.findById(objectionId);
        if (objection == null) {
            throw new ApiException(404, "异议不存在");
        }
        if (objection.getStatus() == null || objection.getStatus() != OBJECTION_PENDING) {
            throw new ApiException(409, "该异议已处理，请刷新后重试");
        }

        String note = clean(request.note());
        if (note.length() > 255) {
            throw new ApiException(400, "处理说明不能超过 255 个字符");
        }

        boolean accepted = request.accepted();
        if (accepted) {
            Application application = applicationMapper.findById(objection.getApplicationId());
            if (application == null) {
                throw new ApiException(404, "异议对应的申请不存在");
            }
            if (application.getStatus() == ApplicationStatus.APPROVED.getCode()) {
                String reason = "【公示异议成立】" + objection.getReason();
                if (reason.length() > 255) {
                    reason = reason.substring(0, 255);
                }
                int changed = applicationMapper.updateStatus(
                        application.getId(),
                        ApplicationStatus.APPROVED.getCode(),
                        ApplicationStatus.TEACHER_REJECTED.getCode(),
                        reason);
                if (changed == 0) {
                    throw new ApiException(409, "申请状态已变化，请刷新后重试");
                }
                recordHistory(application.getId(), "OBJECTION_ACCEPT",
                        ApplicationStatus.APPROVED.getCode(),
                        ApplicationStatus.TEACHER_REJECTED.getCode(),
                        admin, objection.getReason());
            }
        }

        int updated = objectionMapper.markHandled(
                objectionId,
                accepted ? OBJECTION_ACCEPTED : OBJECTION_REJECTED,
                note,
                admin.getId());
        if (updated == 0) {
            throw new ApiException(409, "该异议已被处理，请刷新后重试");
        }
        return objectionMapper.findViewById(objectionId);
    }

    // ------------------------------------------------------------------
    // 用户管理
    // ------------------------------------------------------------------
    public List<User> listUsers(String rawUserId) {
        requireAdmin(rawUserId);
        return userMapper.findAll();
    }

    @Transactional
    public User createUser(String rawUserId, AdminUserRequest request) {
        requireAdmin(rawUserId);
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }

        String username = clean(request.username());
        if (!username.matches(USERNAME_PATTERN)) {
            throw new ApiException(400, "账号只能包含字母、数字、下划线，长度 3-50");
        }
        if (userMapper.findByUsername(username) != null) {
            throw new ApiException(409, "账号已存在");
        }

        String password = request.password() == null ? "" : request.password();
        validatePassword(password);

        String realName = clean(request.realName());
        validateRealName(realName);

        Role role = parseRole(request.role());
        Long clubId = resolveClubId(role, request.clubId());

        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setRealName(realName);
        user.setRole(role.name());
        user.setClubId(clubId);
        user.setEnabled(Boolean.TRUE);
        userMapper.insert(user);

        if (role == Role.CLUB_LEADER && clubId != null) {
            bindLeaderIfClubEmpty(clubId, user.getId());
        }
        return userMapper.findById(user.getId());
    }

    @Transactional
    public User updateUser(String rawUserId, Long id, AdminUserUpdateRequest request) {
        User admin = requireAdmin(rawUserId);
        User target = requireUserById(id);
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }

        String realName = clean(request.realName());
        validateRealName(realName);
        Role role = parseRole(request.role());
        boolean enabled = request.enabled() == null
                ? Boolean.TRUE.equals(target.getEnabled())
                : request.enabled();

        boolean self = admin.getId().equals(target.getId());
        if (self && role != Role.ADMIN) {
            throw new ApiException(400, "不能修改自己的角色");
        }
        if (self && !enabled) {
            throw new ApiException(400, "不能停用当前登录的管理员账号");
        }

        Long clubId = resolveClubId(role, request.clubId());

        // 负责人发生变化：原社团的 leader_id 要清掉；新社团没有负责人就补上
        Club leading = clubMapper.findByLeaderId(target.getId());
        if (role != Role.CLUB_LEADER) {
            if (leading != null) {
                clubMapper.updateLeader(leading.getId(), null);
            }
        } else {
            if (leading != null && !leading.getId().equals(clubId)) {
                clubMapper.updateLeader(leading.getId(), null);
            }
            if (clubId != null) {
                bindLeaderIfClubEmpty(clubId, target.getId());
            }
        }

        target.setRealName(realName);
        target.setRole(role.name());
        target.setClubId(clubId);
        target.setEnabled(enabled);
        userMapper.updateProfile(target);
        return userMapper.findById(id);
    }

    public void resetPassword(String rawUserId, Long id, PasswordResetRequest request) {
        requireAdmin(rawUserId);
        requireUserById(id);
        String password = request == null || request.password() == null ? "" : request.password();
        validatePassword(password);
        userMapper.updatePassword(id, password);
    }

    // ------------------------------------------------------------------
    // 社团管理
    // ------------------------------------------------------------------
    public List<ClubView> listClubs(String rawUserId) {
        requireAdmin(rawUserId);
        return clubMapper.findAllViews();
    }

    @Transactional
    public ClubView createClub(String rawUserId, AdminClubRequest request) {
        requireAdmin(rawUserId);
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }

        String name = validateClubName(request.name());
        String description = validateClubDescription(request.description());
        if (clubMapper.countByName(name, 0L) > 0) {
            throw new ApiException(409, "社团名称已存在");
        }

        Long leaderId = request.leaderId();
        if (leaderId != null) {
            validateLeader(leaderId, null);
        }

        Club club = new Club();
        club.setName(name);
        club.setDescription(description);
        club.setLeaderId(leaderId);
        clubMapper.insert(club);

        if (leaderId != null) {
            clubMapper.bindUserClub(leaderId, club.getId());
        }
        return clubMapper.findViewById(club.getId());
    }

    @Transactional
    public ClubView updateClub(String rawUserId, Long id, AdminClubRequest request) {
        requireAdmin(rawUserId);
        Club club = clubMapper.findById(id);
        if (club == null) {
            throw new ApiException(404, "社团不存在");
        }
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }

        String name = validateClubName(request.name());
        String description = validateClubDescription(request.description());
        if (clubMapper.countByName(name, id) > 0) {
            throw new ApiException(409, "社团名称已存在");
        }

        Long newLeaderId = request.leaderId();
        if (newLeaderId != null) {
            validateLeader(newLeaderId, id);
        }
        Long oldLeaderId = club.getLeaderId();

        club.setName(name);
        club.setDescription(description);
        club.setLeaderId(newLeaderId);
        clubMapper.update(club);

        if (newLeaderId != null) {
            clubMapper.bindUserClub(newLeaderId, id);
        }
        if (oldLeaderId != null && !oldLeaderId.equals(newLeaderId)) {
            clubMapper.unbindUserClub(oldLeaderId, id);
        }
        return clubMapper.findViewById(id);
    }

    // ------------------------------------------------------------------
    // 私有工具方法
    // ------------------------------------------------------------------
    private void recordHistory(Long applicationId, String action, Integer fromStatus,
                               int toStatus, User operator, String note) {
        ApplicationHistory history = new ApplicationHistory();
        history.setApplicationId(applicationId);
        history.setAction(action);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setOperatorId(operator.getId());
        history.setOperatorName(operator.getRealName());
        history.setOperatorRole(operator.getRole());
        history.setNote(note == null || note.isEmpty() ? null : note);
        historyMapper.insert(history);
    }

    private User requireAdmin(String rawUserId) {
        User user = userGuard.requireUser(rawUserId);
        return userGuard.requireRole(user, Role.ADMIN);
    }

    private User requireUserById(Long id) {
        if (id == null) {
            throw new ApiException(400, "用户 id 不能为空");
        }
        User user = userMapper.findById(id);
        if (user == null) {
            throw new ApiException(404, "用户不存在");
        }
        return user;
    }

    private Role parseRole(String rawRole) {
        Role role = Role.fromCode(rawRole);
        if (role == null) {
            throw new ApiException(400, "角色不合法，只能是 STUDENT / CLUB_LEADER / TEACHER / ADMIN");
        }
        return role;
    }

    private Long resolveClubId(Role role, Long clubId) {
        if (role != Role.STUDENT && role != Role.CLUB_LEADER) {
            return null;
        }
        if (clubId == null) {
            return null;
        }
        if (clubMapper.findById(clubId) == null) {
            throw new ApiException(400, "所选社团不存在");
        }
        return clubId;
    }

    private void bindLeaderIfClubEmpty(Long clubId, Long leaderId) {
        Club club = clubMapper.findById(clubId);
        if (club != null && club.getLeaderId() == null) {
            clubMapper.updateLeader(clubId, leaderId);
        }
    }

    private void validateLeader(Long leaderId, Long ownClubId) {
        User leader = userMapper.findById(leaderId);
        if (leader == null) {
            throw new ApiException(400, "所选负责人不存在");
        }
        if (!Role.CLUB_LEADER.name().equals(leader.getRole())) {
            throw new ApiException(400, "只能选择社团负责人角色的账号");
        }
        if (!Boolean.TRUE.equals(leader.getEnabled())) {
            throw new ApiException(400, "该账号已停用，不能设为负责人");
        }
        Club leading = clubMapper.findByLeaderId(leaderId);
        if (leading != null && !leading.getId().equals(ownClubId)) {
            throw new ApiException(400, "该账号已经是「" + leading.getName() + "」的负责人");
        }
    }

    private String validateClubName(String rawName) {
        String name = clean(rawName);
        if (name.isEmpty()) {
            throw new ApiException(400, "社团名称不能为空");
        }
        if (name.length() > 50) {
            throw new ApiException(400, "社团名称不能超过 50 个字符");
        }
        return name;
    }

    private String validateClubDescription(String rawDescription) {
        String description = clean(rawDescription);
        if (description.length() > 255) {
            throw new ApiException(400, "社团简介不能超过 255 个字符");
        }
        return description.isEmpty() ? null : description;
    }

    private void validateRealName(String realName) {
        if (realName.isEmpty()) {
            throw new ApiException(400, "姓名不能为空");
        }
        if (realName.length() > 50) {
            throw new ApiException(400, "姓名不能超过 50 个字符");
        }
    }

    private void validatePassword(String password) {
        if (password.length() < 6 || password.length() > 100) {
            throw new ApiException(400, "密码长度需在 6 到 100 个字符之间");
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

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String statusLabel(Integer status) {
        if (status == null) {
            return "";
        }
        for (ApplicationStatus item : ApplicationStatus.values()) {
            if (item.getCode() == status) {
                return item.getLabel();
            }
        }
        return String.valueOf(status);
    }

    private String formatTime(LocalDateTime value) {
        return value == null ? "" : value.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private byte[] toCsv(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(csvLine(headers));
        for (List<String> row : rows) {
            sb.append(csvLine(row));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvLine(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(csvCell(values.get(i)));
        }
        return sb.append('\n').toString();
    }

    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        boolean needQuote = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needQuote ? "\"" + escaped + "\"" : escaped;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
