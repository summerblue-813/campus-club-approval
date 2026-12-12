package com.example.club.dto;

/**
 * approved=true 通过；approved=false 驳回，此时 reason 必填。
 */
public record ReviewRequest(Boolean approved, String reason) {
}
