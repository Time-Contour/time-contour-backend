package com.timecontour.ai.internal.risk.deepseek;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekRecommendedAction(
        String title,
        String reason,
        String responsibleRole,
        int dueInDays
) {
}
