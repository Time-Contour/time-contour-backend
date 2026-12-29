package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.entity.TaskComment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface TaskCommentRepository extends JpaRepository<TaskComment, UUID> {
    /**
     * Находит комментарии задачи с сортировкой по времени создания и идентификатору по убыванию.
     */
    Page<TaskComment> findByTaskIdOrderByCreatedAtDescIdDesc(UUID task, Pageable page);

    /**
     * Проверяет наличие записи по идентификатору задачи.
     */
    boolean existsByTaskId(UUID task);

    /**
     * Одним запросом загружает последние комментарии для набора задач.
     */
    @Query(value = """
        select * from (select c.*, row_number() over(partition by task_id order by created_at desc,id) rn
        from task_comments c where task_id in (:ids)) recent where rn<=:limit order by created_at desc,id
        """, nativeQuery = true)
    List<TaskComment> recent(Collection<UUID> ids, int limit);

    @Query("""
        select c.taskId as task, c.reportDate as dayOfReport, sum(c.completedVolumeDelta) as total
        from TaskComment c where c.taskId in :ids and c.reportDate between :start and :today
        and c.completedVolumeDelta is not null group by c.taskId,c.reportDate order by c.reportDate
        """)
    List<DailyTotal> output(Collection<UUID> ids, LocalDate start, LocalDate today);

    interface DailyTotal {
        /**
         * Возвращает идентификатор задачи.
         */
        UUID getTask();

        /**
         * Возвращает дату сменного отчёта.
         */
        LocalDate getDayOfReport();

        /**
         * Возвращает суммарный объём выполненных работ.
         */
        BigDecimal getTotal();
    }
}
