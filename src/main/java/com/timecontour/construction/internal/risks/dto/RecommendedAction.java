package com.timecontour.construction.internal.risks.dto;

public record RecommendedAction(
        String title,
        String reason,
        String responsibleRole,
        int dueInDays
) {
}
