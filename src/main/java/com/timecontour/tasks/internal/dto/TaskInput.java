package com.timecontour.tasks.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Schema(example = """
    {"departmentId":"123e4567-e89b-12d3-a456-426614174000","code":"W-001",
    "title":"Подготовка основания","description":"Проверить готовность поверхности",
    "plannedStart":"2026-12-31","plannedEnd":"2027-01-05","status":"OPEN","location":"Корпус А","relatedIds":[]}
    """)
public record TaskInput(@NotNull UUID departmentId, UUID assigneeMemberId,
                        @NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 220) String title,
                        @Size(max = 4000) String description, LocalDate plannedStart, @NotNull LocalDate plannedEnd,
                        String status, @Size(max = 180) String location, Long version,
                        @Size(max = 30) Set<@NotNull UUID> relatedIds) {
}
