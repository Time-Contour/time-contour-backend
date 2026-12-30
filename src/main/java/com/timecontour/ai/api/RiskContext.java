package com.timecontour.ai.api;

import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.api.dto.RiskShiftReportFact;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Общий вход AI: задачи без повторов, идентификаторы целей анализа и связанные отчёты.
 */
public record RiskContext(String revision, LocalDate today, List<RiskTaskFact> tasks,
                          List<UUID> taskIdsToAnalyze, List<RiskShiftReportFact> shiftReports) {
}
