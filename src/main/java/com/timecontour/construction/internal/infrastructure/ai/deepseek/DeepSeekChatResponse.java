package com.timecontour.construction.internal.infrastructure.ai.deepseek;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekChatResponse(List<DeepSeekChoice> choices) {
}
