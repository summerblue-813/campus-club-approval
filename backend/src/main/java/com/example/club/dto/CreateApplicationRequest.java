package com.example.club.dto;

import java.math.BigDecimal;

public record CreateApplicationRequest(
        String activityName,
        String location,
        BigDecimal budget,
        String reason,
        String attachmentPath
) {
}
