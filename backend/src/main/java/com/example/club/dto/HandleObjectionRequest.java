package com.example.club.dto;

/** 管理员处理异议：accepted=true 成立，false 不成立 */
public record HandleObjectionRequest(Boolean accepted, String note) {
}
