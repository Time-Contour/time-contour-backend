package com.timecontour.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatTurn(
        @NotBlank @Size(max = 4000) String role,
        @NotBlank @Size(max = 4000) String content
) {
}