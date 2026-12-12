package com.example.club.service;

import com.example.club.common.ApiException;
import com.example.club.dto.CreateObjectionRequest;
import com.example.club.dto.PublicityView;
import com.example.club.entity.Application;
import com.example.club.entity.ApplicationStatus;
import com.example.club.entity.Objection;
import com.example.club.entity.User;
import com.example.club.mapper.ApplicationMapper;
import com.example.club.mapper.ObjectionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 公示与异议（公开侧）：
 * - 公示列表 = 所有状态为「已通过（2）」的申请，任何人可看；
 * - 提出异议需要登录（任意角色），只针对公示中的申请。
 */
@Service
public class PublicityService {

    private static final int MAX_REASON_LENGTH = 200;

    private final UserGuard userGuard;
    private final ApplicationMapper applicationMapper;
    private final ObjectionMapper objectionMapper;

    public PublicityService(UserGuard userGuard,
                            ApplicationMapper applicationMapper,
                            ObjectionMapper objectionMapper) {
        this.userGuard = userGuard;
        this.applicationMapper = applicationMapper;
        this.objectionMapper = objectionMapper;
    }

    public List<PublicityView> listPublicity() {
        return applicationMapper.findPublicity();
    }

    @Transactional
    public Objection submitObjection(String rawUserId, Long applicationId, CreateObjectionRequest request) {
        User user = userGuard.requireUser(rawUserId);

        if (applicationId == null) {
            throw new ApiException(400, "申请 id 不能为空");
        }
        if (request == null) {
            throw new ApiException(400, "请求参数不能为空");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new ApiException(400, "请填写异议理由");
        }
        if (reason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(400, "异议理由不能超过 " + MAX_REASON_LENGTH + " 个字符");
        }

        Application application = applicationMapper.findById(applicationId);
        if (application == null) {
            throw new ApiException(404, "申请不存在");
        }
        if (application.getStatus() != ApplicationStatus.APPROVED.getCode()) {
            throw new ApiException(400, "只有公示中的申请可以提出异议");
        }

        Objection objection = new Objection();
        objection.setApplicationId(applicationId);
        objection.setSubmitterId(user.getId());
        objection.setSubmitterName(user.getRealName());
        objection.setReason(reason);
        objection.setStatus(0);
        objectionMapper.insert(objection);
        return objectionMapper.findById(objection.getId());
    }
}
