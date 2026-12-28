package com.timecontour.construction.internal.risk;

public record RiskRecommendation(
        String title,
        String reason,
        String responsibleRole,
        int dueInDays
) {
}
