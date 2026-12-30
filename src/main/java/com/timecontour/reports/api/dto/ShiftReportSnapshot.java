package com.timecontour.reports.api.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

/**
 * Снимок отчёта и идентификаторов его задач; данные задач хранятся в общем контексте.
 */
public record ShiftReportSnapshot(UUID id, UUID authorMemberId, LocalDate reportDate, String description,
                                  Instant updatedAt, List<UUID> taskIds) {
    /**
     * Защищает список связей снимка от последующего изменения.
     */
    public ShiftReportSnapshot {
        taskIds = List.copyOf(taskIds);
    }
}
