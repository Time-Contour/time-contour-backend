package com.timecontour.ai.internal.chat.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssistantChatRequest(
        @NotEmpty @Size(max = 20) List<@NotNull @Valid ChatTurn> messages
) {
}