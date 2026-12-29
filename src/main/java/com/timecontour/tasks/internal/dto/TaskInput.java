package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskInput(@NotNull UUID departmentId, UUID assigneeMemberId,
                        @NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 220) String title,
                        @Size(max = 4000) String description, LocalDate plannedStart, @NotNull LocalDate plannedEnd,
                        LocalDate expectedCompletionDate, @Size(max = 1000) String blockedReason, String status,
                        @Positive @Digits(integer = 11, fraction = 3) BigDecimal plannedVolume,
                        @Size(max = 24) String unit,
                        @Size(max = 180) String location, Long version, @Size(max = 30) Set<@NotNull UUID> relatedIds) {

}
