package com.timecontour.tasks.api.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

public record TaskSnapshot(UUID id, String code, String title, String description, UUID departmentId,
                           UUID assigneeMemberId,
                           String status, LocalDate plannedStart, LocalDate plannedEnd, String location,
                           List<TaskNoteSnapshot> comments, List<UUID> relatedTaskIds, Instant updatedAt) {
    /**
     * Защищает снимок от последующего изменения коллекций.
     */
    public TaskSnapshot {
        comments = List.copyOf(comments);
        relatedTaskIds = List.copyOf(relatedTaskIds);
    }
}
