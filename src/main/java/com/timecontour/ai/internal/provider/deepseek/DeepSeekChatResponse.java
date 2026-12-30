package com.timecontour.ai.internal.provider.deepseek;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekChatResponse(List<DeepSeekChoice> choices) {
}
