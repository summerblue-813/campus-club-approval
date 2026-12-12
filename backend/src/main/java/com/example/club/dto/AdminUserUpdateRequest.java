package com.example.club.dto;

/** 管理员修改用户，密码走单独的重置接口 */
public record AdminUserUpdateRequest(
        String realName,
        String role,
        Long clubId,
        Boolean enabled
) {
}
