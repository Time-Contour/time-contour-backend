package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;

public record TaskStatusRequest(@NotBlank String status, @NotNull Long version) {
}
