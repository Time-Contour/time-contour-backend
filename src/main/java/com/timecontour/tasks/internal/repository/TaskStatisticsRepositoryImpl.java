package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.dto.TaskStatusTotals;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.util.EnumMap;
import java.util.Map;

@RequiredArgsConstructor
public class TaskStatisticsRepositoryImpl implements TaskStatisticsRepository {
    private final EntityManager entityManager;

    /** Использует предикат видимости списка задач без пагинации. */
    @Override
    public TaskStatusTotals statusTotals(Specification<Task> visibility) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = builder.createTupleQuery();
        Root<Task> task = query.from(Task.class);
        Path<TaskStatus> status = task.get("status");
        query.select(builder.tuple(status, builder.count(task)))
            .where(visibility.toPredicate(task, query, builder))
            .groupBy(status);
        Map<TaskStatus, Long> totals = new EnumMap<>(TaskStatus.class);
        long total = 0;
        for (Tuple row : entityManager.createQuery(query).getResultList()) {
            long count = row.get(1, Long.class);
            totals.put(row.get(0, TaskStatus.class), count);
            total += count;
        }
        return new TaskStatusTotals(total, Map.copyOf(totals));
    }
}
