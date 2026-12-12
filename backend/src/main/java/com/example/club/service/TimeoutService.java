package com.example.club.service;

import com.example.club.entity.Application;
import com.example.club.entity.ApplicationStatus;
import com.example.club.mapper.ApplicationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 超时扫描：
 * - 超过 remindMinutes 仍在「待社团初审 / 待团委审批」的申请，给对应审核人发一条催办消息；
 * - 超过 escalateMinutes 仍未处理，打上 escalated 标记并通知所有管理员。
 *
 * 两个阈值都用「分钟」配置，默认 2880（48h）/ 4320（72h）。
 * 答辩演示时可以通过环境变量改成 2 / 3 分钟，不影响正常业务。
 */
@Service
public class TimeoutService {

    private static final Logger log = LoggerFactory.getLogger(TimeoutService.class);

    private final ApplicationMapper applicationMapper;
    private final MessageService messageService;
    private final long remindMinutes;
    private final long escalateMinutes;

    public TimeoutService(ApplicationMapper applicationMapper,
                          MessageService messageService,
                          @Value("${app.timeout.remind-minutes:2880}") long remindMinutes,
                          @Value("${app.timeout.escalate-minutes:4320}") long escalateMinutes) {
        this.applicationMapper = applicationMapper;
        this.messageService = messageService;
        this.remindMinutes = remindMinutes;
        this.escalateMinutes = escalateMinutes;
    }

    @Transactional
    public void scan() {
        List<Application> remindList = applicationMapper.findRemindCandidates(remindMinutes);
        for (Application application : remindList) {
            String stage = application.getStatus() == ApplicationStatus.PENDING_CLUB.getCode()
                    ? "初审" : "复审";
            String content = "【催办】「" + application.getActivityName() + "」已超过 "
                    + humanize(remindMinutes) + "未" + stage + "，请尽快处理。";
            if (application.getStatus() == ApplicationStatus.PENDING_CLUB.getCode()) {
                messageService.notifyClubLeaders(application.getClubId(), content);
            } else {
                messageService.notifyTeachers(content);
            }
            applicationMapper.markReminded(application.getId());
            log.info("超时催办: applicationId={}, status={}, minutes={}",
                    application.getId(), application.getStatus(), remindMinutes);
        }

        List<Application> escalateList = applicationMapper.findEscalateCandidates(escalateMinutes);
        for (Application application : escalateList) {
            String content = "【超时升级】「" + application.getActivityName() + "」已超过 "
                    + humanize(escalateMinutes) + "未处理（当前状态："
                    + statusLabel(application.getStatus()) + "），已标记为超时升级，请关注。";
            messageService.notifyAdmins(content);
            applicationMapper.markEscalated(application.getId());
            log.info("超时升级: applicationId={}, status={}, minutes={}",
                    application.getId(), application.getStatus(), escalateMinutes);
        }
    }

    /** 48h 显示成「48 小时」，2 显示成「2 分钟」，便于演示时消息也合理 */
    private String humanize(long minutes) {
        if (minutes > 0 && minutes % 60 == 0) {
            return (minutes / 60) + " 小时";
        }
        return minutes + " 分钟";
    }

    private String statusLabel(Integer status) {
        if (status == null) {
            return "未知";
        }
        for (ApplicationStatus item : ApplicationStatus.values()) {
            if (item.getCode() == status) {
                return item.getLabel();
            }
        }
        return String.valueOf(status);
    }
}
