package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.dto.TaskStatusTotals;
import com.timecontour.tasks.internal.entity.Task;
import org.springframework.data.jpa.domain.Specification;

public interface TaskStatisticsRepository {
    /** Группирует доступные задачи по статусам в одном запросе. */
    TaskStatusTotals statusTotals(Specification<Task> visibility);
}
