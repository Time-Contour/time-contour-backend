package com.timecontour.construction.internal.risks.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record RiskDecisionRequest(
        @NotBlank @Size(max = 500) String decision,
        @NotBlank @Size(max = 1000) String action,
        UUID responsibleUserId,
        LocalDate followUpDate
) {
}
