package com.timecontour.ai.internal.dto;

import com.timecontour.ai.internal.config.ChatRequestLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatTurn(
    @NotBlank @Pattern(regexp = "user|assistant") String role,
    @NotBlank @Size(max = ChatRequestLimits.MAX_MESSAGE_CHARACTERS) String content
) {
}
