package com.timecontour.ai.api;

public record RiskRecommendation(
        String title,
        String reason,
        String responsibleRole,
        int dueInDays
) {
}
