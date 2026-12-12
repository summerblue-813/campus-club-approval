package com.example.club.service;

import com.example.club.common.ApiException;
import com.example.club.entity.Application;
import com.example.club.entity.Message;
import com.example.club.entity.Role;
import com.example.club.entity.User;
import com.example.club.mapper.MessageMapper;
import com.example.club.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 站内消息：不做 WebSocket，前端按需查询未读数和最近消息。
 * 消息由申请流程的关键节点自动生成，不开放“手动发消息”接口。
 */
@Service
public class MessageService {

    public static final int MAX_CONTENT_LENGTH = 500;

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final UserGuard userGuard;

    public MessageService(MessageMapper messageMapper,
                          UserMapper userMapper,
                          UserGuard userGuard) {
        this.messageMapper = messageMapper;
        this.userMapper = userMapper;
        this.userGuard = userGuard;
    }

    // ------------------------------------------------------------------
    // 查询 / 已读
    // ------------------------------------------------------------------
    public List<Message> recent(String rawUserId) {
        User user = userGuard.requireUser(rawUserId);
        return messageMapper.findRecent(user.getId());
    }

    public long unreadCount(String rawUserId) {
        User user = userGuard.requireUser(rawUserId);
        return messageMapper.countUnread(user.getId());
    }

    public void markRead(String rawUserId, Long id) {
        User user = userGuard.requireUser(rawUserId);
        if (id == null) {
            throw new ApiException(400, "消息 id 不能为空");
        }
        messageMapper.markRead(id, user.getId());
    }

    public void markAllRead(String rawUserId) {
        User user = userGuard.requireUser(rawUserId);
        messageMapper.markAllRead(user.getId());
    }

    // ------------------------------------------------------------------
    // 流程触发
    // ------------------------------------------------------------------
    /** 学生提交申请 -> 通知本社团负责人 */
    public void notifyClubLeaders(Application application, String studentName) {
        String content = studentName + "提交了活动申请「" + application.getActivityName()
                + "」，请及时初审。";
        notifyClubLeaders(application.getClubId(), content);
    }

    /** 按社团给负责人发消息（催办等场景复用） */
    public void notifyClubLeaders(Long clubId, String content) {
        if (clubId == null) {
            return;
        }
        for (User leader : userMapper.findEnabledClubLeaders(clubId)) {
            send(leader.getId(), content);
        }
    }

    /** 社团初审通过 -> 通知团委老师 */
    public void notifyTeachers(String content) {
        for (User teacher : userMapper.findEnabledByRole(Role.TEACHER.name())) {
            send(teacher.getId(), content);
        }
    }

    /** 超时升级 -> 通知所有管理员 */
    public void notifyAdmins(String content) {
        for (User admin : userMapper.findEnabledByRole(Role.ADMIN.name())) {
            send(admin.getId(), content);
        }
    }

    /** 审批结果 -> 通知学生本人 */
    public void notifyStudent(Long studentId, String content) {
        send(studentId, content);
    }

    private void send(Long userId, String content) {
        if (userId == null || content == null || content.isBlank()) {
            return;
        }
        String text = content.length() > MAX_CONTENT_LENGTH
                ? content.substring(0, MAX_CONTENT_LENGTH)
                : content;

        Message message = new Message();
        message.setUserId(userId);
        message.setContent(text);
        message.setIsRead(Boolean.FALSE);
        messageMapper.insert(message);
    }
}
