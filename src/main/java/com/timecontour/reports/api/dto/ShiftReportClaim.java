package com.timecontour.reports.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * Независимое резервирование всех готовых отчётов проекта.
 */
public record ShiftReportClaim(UUID projectId, UUID token, List<ShiftReportSnapshot> snapshots) {
}
