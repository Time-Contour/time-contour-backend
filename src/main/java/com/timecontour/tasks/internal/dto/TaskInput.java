package com.timecontour.tasks.internal.dto;

import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record TaskInput(@NotNull UUID departmentId, UUID assigneeMemberId,
        @NotBlank @Size(max=40) String code, @NotBlank @Size(max=220) String title,
        @Size(max=4000) String description, LocalDate plannedStart, @NotNull LocalDate plannedEnd,
        LocalDate expectedCompletionDate, @Size(max=1000) String blockedReason, String status,
        @Positive @Digits(integer=11,fraction=3) BigDecimal plannedVolume, @Size(max=24) String unit,
        @Size(max=180) String location, Long version, @Size(max=30) Set<@NotNull UUID> relatedIds) {

    public record Comment(@NotNull UUID requestId, @NotBlank @Size(max=3000) String text,
                          LocalDate reportDate, @Positive @Digits(integer=11,fraction=3) BigDecimal completedVolumeDelta,
                          @PositiveOrZero Integer workerCount, @PositiveOrZero @Digits(integer=4,fraction=2) BigDecimal downtimeHours,
                          @Size(max=300) String downtimeReason) {}
    public record Relation(@NotNull UUID relatedTaskId) {}
    public record Assign(UUID assigneeMemberId, @NotNull Long version) {}
    public record StatusChange(@NotBlank String status, @Size(max=1000) String blockedReason, LocalDate expectedCompletionDate, @NotNull Long version) {}
    public record Review(@NotBlank @Size(max=1000) String comment) {}
}
