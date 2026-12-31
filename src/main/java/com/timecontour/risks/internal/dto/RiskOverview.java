package com.timecontour.risks.internal.dto;

import com.timecontour.tasks.api.dto.TaskAnalysisSummary;

/** Сводка рисков без списка карточек и связей. */
public record RiskOverview(long total, TaskAnalysisSummary analysis) {
}
