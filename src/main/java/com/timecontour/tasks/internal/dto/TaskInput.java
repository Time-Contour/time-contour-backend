package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public record TaskInput(@NotNull UUID departmentId, UUID assigneeMemberId,
                        @NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 220) String title,
                        @Size(max = 4000) String description, LocalDate plannedStart, @NotNull LocalDate plannedEnd,
                        String status, @Size(max = 180) String location, Long version,
                        @Size(max = 30) Set<@NotNull UUID> relatedIds) {
}
