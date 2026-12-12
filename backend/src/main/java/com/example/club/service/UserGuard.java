package com.example.club.service;

import com.example.club.common.ApiException;
import com.example.club.entity.Role;
import com.example.club.entity.User;
import com.example.club.mapper.UserMapper;
import org.springframework.stereotype.Service;

/**
 * 统一处理「登录态 + 角色校验」，供申请流程和管理员看板复用。
 * 极简演示用 X-User-Id 请求头，不做 JWT/Session。
 */
@Service
public class UserGuard {

    private final UserMapper userMapper;

    public UserGuard(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public User requireUser(String rawUserId) {
        if (rawUserId == null || rawUserId.isBlank()) {
            throw new ApiException(401, "请先登录");
        }
        long userId;
        try {
            userId = Long.parseLong(rawUserId.trim());
        } catch (NumberFormatException e) {
            throw new ApiException(401, "登录信息无效，请重新登录");
        }
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new ApiException(401, "用户不存在，请重新登录");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new ApiException(403, "账号已停用，请联系管理员");
        }
        return user;
    }

    /** 只接受单个角色；需要多角色放行时在这里加 requireAnyRole(User, Role...) */
    public User requireRole(User user, Role requiredRole) {
        if (!requiredRole.name().equals(user.getRole())) {
            throw new ApiException(403, "当前角色无权执行该操作");
        }
        return user;
    }
}
