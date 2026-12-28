package com.timecontour.construction.internal.works.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record WorkCreateRequest(
        @NotBlank @Size(max = 40) String code,
        @NotBlank @Size(max = 220) String title,
        @Size(max = 1500) String description,
        @Size(max = 180) String location,
        @NotBlank @Size(max = 24) String unit,
        @NotNull @DecimalMin("0.001") BigDecimal plannedVolume,
        @NotNull LocalDate planStartDate,
        @NotNull LocalDate planEndDate,
        UUID responsibleUserId,
        UUID brigadierUserId,
        @Size(max = 120) String crewName
) {
}
