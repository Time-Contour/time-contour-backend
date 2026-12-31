package com.timecontour.reports.api.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Независимое резервирование всех готовых отчётов проекта.
 */
public record ShiftReportClaim(UUID projectId, Map<UUID, Long> versions, List<ShiftReportSnapshot> snapshots) {
}
