package com.timecontour.construction.internal.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReportsView(
        long reportCount,
        BigDecimal completedVolume,
        BigDecimal downtimeHours,
        long reportedWorkCount,
        List<ReportView> latestReports,
        List<WeeklyProgress> weeklyProgress
) {
}
