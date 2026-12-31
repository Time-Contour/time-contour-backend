package com.timecontour.ai.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.timecontour.ai.internal.config.ChatRequestLimits;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(example = """
    {"messages":[{"role":"user","content":"Как сократить отставание от графика?"}]}
    """)
public record AssistantChatRequest(
    @NotEmpty @Size(max = ChatRequestLimits.MAX_MESSAGES) List<@NotNull @Valid ChatTurn> messages
) {
}
