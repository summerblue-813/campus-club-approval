package com.example.club.dto;

/** 管理员新增用户 */
public record AdminUserRequest(
        String username,
        String password,
        String realName,
        String role,
        Long clubId
) {
}
