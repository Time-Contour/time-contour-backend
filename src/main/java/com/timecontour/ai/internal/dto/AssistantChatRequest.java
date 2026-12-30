package com.timecontour.ai.internal.dto;

import com.timecontour.ai.internal.config.ChatRequestLimits;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssistantChatRequest(
    @NotEmpty @Size(max = ChatRequestLimits.MAX_MESSAGES) List<@NotNull @Valid ChatTurn> messages
) {
}
