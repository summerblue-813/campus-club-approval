package com.example.club.dto;

import java.util.List;

/** 管理员图表数据：状态分布、社团分布、近 7 天提交趋势 */
public record ChartStats(
        List<StatusCount> byStatus,
        List<ClubCount> byClub,
        List<TrendPoint> trend
) {
}
