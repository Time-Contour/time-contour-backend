package com.timecontour.construction.internal.works.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WorkReportRequest(
        @NotNull @PastOrPresent LocalDate reportDate,
        @NotNull @DecimalMin("0.001") BigDecimal completedVolume,
        @NotNull @Min(1) Integer workerCount,
        @NotNull @DecimalMin("0.0") BigDecimal downtimeHours,
        @Size(max = 300) String downtimeReason,
        @Size(max = 1200) String comment
) {
}
