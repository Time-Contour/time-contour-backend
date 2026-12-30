package com.timecontour.risks.internal.dto;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.reports.api.dto.ShiftReportClaim;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskSnapshot;

import java.util.List;
import java.util.UUID;

/**
 * Единый пакет AI-анализа с независимыми резервированиями задач и отчётов.
 */
public record RiskJob(UUID projectId, UUID analysisId, TaskClaim taskClaim, ShiftReportClaim reportClaim,
                      List<TaskSnapshot> taskSnapshots, RiskContext input, String hash) {
}
