package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public record TaskStatusRequest(@NotBlank String status, @Size(max = 1000) String blockedReason,
                                LocalDate expectedCompletionDate, @NotNull Long version) {
}
