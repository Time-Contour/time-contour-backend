package com.timecontour.assistant.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AssistantChatRequest(
        @NotEmpty @Size(max = 20) List<@Valid ChatTurn> messages
) {
}