package com.timecontour.risks.internal.dto;

import com.timecontour.risks.internal.entity.AiRisk.Severity;
import com.timecontour.tasks.api.dto.TaskAnalysisSummary;

import java.util.Map;

/** Сводка рисков без списка карточек и связей. */
public record RiskOverview(long total, TaskAnalysisSummary analysis, Map<Severity, Long> severities) {
}
