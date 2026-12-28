package com.timecontour.construction.internal.infrastructure.ai.deepseek;

import tools.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekChoice(DeepSeekResponseMessage message) {
}
