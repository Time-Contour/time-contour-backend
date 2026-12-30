package com.timecontour.ai.internal.provider.deepseek;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record DeepSeekChatRequest(
    String model,
    List<DeepSeekChatMessage> messages,

    @JsonProperty("response_format")
    DeepSeekResponseFormat responseFormat,

    double temperature,

    @JsonProperty("max_tokens")
    int maxTokens,

    DeepSeekThinking thinking
) {
}
