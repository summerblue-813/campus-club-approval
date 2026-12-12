package com.example.club.dto;

import com.example.club.entity.User;

/**
 * 登录后返回给前端的用户信息，绝不返回密码。
 */
public record UserView(
        Long id,
        String username,
        String realName,
        String role,
        Long clubId,
        String clubName,
        Boolean enabled
) {
    public static UserView from(User user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getRole(),
                user.getClubId(),
                user.getClubName(),
                user.getEnabled()
        );
    }
}
