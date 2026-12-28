package com.timecontour.construction.internal.dto;

public record RecommendedAction(
        String title,
        String reason,
        String responsibleRole,
        int dueInDays
) {
}
