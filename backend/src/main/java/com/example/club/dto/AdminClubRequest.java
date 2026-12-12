package com.example.club.dto;

/** 管理员新增 / 修改社团 */
public record AdminClubRequest(
        String name,
        String description,
        Long leaderId
) {
}
