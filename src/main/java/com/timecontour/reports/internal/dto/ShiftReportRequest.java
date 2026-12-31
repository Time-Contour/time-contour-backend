package com.timecontour.reports.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Schema(example = """
    {"reportDate":"2026-12-31","description":"Доставлены материалы. Монтаж начнётся после согласования.","taskIds":["123e4567-e89b-12d3-a456-426614174000"]}
    """)
public record ShiftReportRequest(@NotNull LocalDate reportDate,
                                 @NotBlank @Size(max = 4000) String description,
                                 @NotEmpty @Size(max = 100) Set<@NotNull UUID> taskIds,
                                 Long version) {
}
