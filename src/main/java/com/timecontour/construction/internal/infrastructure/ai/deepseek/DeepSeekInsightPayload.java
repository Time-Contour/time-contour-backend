package com.timecontour.construction.internal.infrastructure.ai.deepseek;

import tools.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekInsightPayload(
        String summary,
        List<String> causes,
        List<DeepSeekRecommendedAction> recommendedActions
) {
}
