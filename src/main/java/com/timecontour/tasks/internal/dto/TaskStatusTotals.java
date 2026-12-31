package com.timecontour.tasks.internal.dto;

import com.timecontour.tasks.internal.entity.TaskStatus;
import java.util.Map;

/** Количество доступных задач по статусам независимо от пагинации. */
public record TaskStatusTotals(long total, Map<TaskStatus, Long> statuses) {
}
