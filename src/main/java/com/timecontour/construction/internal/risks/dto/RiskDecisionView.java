package com.timecontour.construction.internal.risks.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record RiskDecisionView(
        UUID id,
        String workCode,
        String decision,
        String action,
        UUID responsibleUserId,
        LocalDate followUpDate,
        UUID authorUserId,
        Instant createdAt
) {
}
