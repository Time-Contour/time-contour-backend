package com.timecontour.reports.internal.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public record ShiftReportRequest(@NotNull LocalDate reportDate,
                                 @NotBlank @Size(max = 4000) String description,
                                 @NotEmpty @Size(max = 100) Set<@NotNull UUID> taskIds,
                                 Long version) {
}
