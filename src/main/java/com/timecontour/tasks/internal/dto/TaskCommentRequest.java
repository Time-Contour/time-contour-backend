package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskCommentRequest(@NotNull UUID requestId, @NotBlank @Size(max = 3000) String text,
                                 LocalDate reportDate,
                                 @Positive @Digits(integer = 11, fraction = 3) BigDecimal completedVolumeDelta,
                                 @PositiveOrZero Integer workerCount,
                                 @PositiveOrZero @Digits(integer = 4, fraction = 2) BigDecimal downtimeHours,
                                 @Size(max = 300) String downtimeReason) {
}
