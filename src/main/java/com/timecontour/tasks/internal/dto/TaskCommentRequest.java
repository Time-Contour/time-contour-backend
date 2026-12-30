package com.timecontour.tasks.internal.dto;

import jakarta.validation.constraints.*;

import java.util.UUID;

public record TaskCommentRequest(@NotNull UUID requestId, @NotBlank @Size(max = 3000) String text) {
}
