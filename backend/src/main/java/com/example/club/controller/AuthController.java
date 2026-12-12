package com.example.club.controller;

import com.example.club.common.ApiException;
import com.example.club.dto.LoginRequest;
import com.example.club.dto.UserView;
import com.example.club.entity.Role;
import com.example.club.entity.User;
import com.example.club.mapper.UserMapper;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserMapper userMapper;

    public AuthController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * 登录：校验账号密码，返回用户信息和角色。
     * 角色统一按 {@link Role} 枚举名返回，前端据此决定跳转到哪个工作台。
     */
    @PostMapping("/login")
    public UserView login(@RequestBody LoginRequest request) {
        if (request == null) {
            throw new ApiException(400, "请输入账号和密码");
        }
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password() == null ? "" : request.password();
        if (username.isEmpty() || password.isEmpty()) {
            throw new ApiException(400, "请输入账号和密码");
        }

        User user = userMapper.findByUsernameAndPassword(username, password);
        if (user == null) {
            throw new ApiException(401, "账号或密码错误");
        }

        // 库里 role 写坏（拼错、空值、旧值）时直接拦下，避免前端拿着一串
        // 无法识别的角色反复跳登录页。
        Role role = Role.fromCode(user.getRole());
        if (role == null) {
            throw new ApiException(403, "该账号的角色配置无效，请联系管理员处理");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new ApiException(403, "账号已停用，请联系管理员");
        }
        user.setRole(role.name());
        return UserView.from(user);
    }
}
