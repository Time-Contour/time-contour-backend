package com.timecontour.construction.internal.works.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ReportView(
        UUID id,
        String workCode,
        String workTitle,
        LocalDate reportDate,
        BigDecimal completedVolume,
        Integer workerCount,
        BigDecimal downtimeHours,
        String downtimeReason,
        String comment,
        UUID authorUserId,
        Instant createdAt
) {
}
