package com.timecontour.ai.internal.provider.deepseek;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekChoice(DeepSeekResponseMessage message) {
}
