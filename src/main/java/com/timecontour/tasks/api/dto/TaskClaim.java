package com.timecontour.tasks.api.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Резервирование задач проекта; контекстные задачи в этот список не входят.
 */
public record TaskClaim(UUID projectId, Map<UUID, Long> versions, List<UUID> reservedTaskIds) {
}
