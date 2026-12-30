package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.entity.Task;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {
    /**
     * Находит записи по идентификаторам проекта и ресурса.
     */
    Optional<Task> findByProjectIdAndId(UUID projectId, UUID id);

    /**
     * Проверяет наличие записи по идентификатору назначенного участника.
     */
    boolean existsByAssigneeMemberId(UUID memberId);

    /**
     * Проверяет наличие записи по идентификатору отдела.
     */
    boolean existsByDepartmentId(UUID department);

    /**
     * Возвращает подходящих кандидатов с учётом заданных фильтров.
     */
    @Query("""
        select t.id from Task t where t.projectId = :project and
        (t.aiStatus = 'PENDING'
        or (t.aiStatus = 'PROCESSING' and t.aiLeaseUntil <= :now)
        or (t.aiStatus = 'RETRY' and t.aiNextAttemptAt <= :now)
        or (t.aiStatus = 'ANALYZED' and t.aiNextAttemptAt <= :now
            and t.status not in ('ACCEPTED', 'COMPLETED')))
        order by t.updatedAt, t.id
        """)
    List<UUID> candidates(UUID project, Instant now, Pageable page);

    interface StateTotals {
        /**
         * Возвращает состояние анализа.
         */
        String getState();

        /**
         * Возвращает количество задач.
         */
        long getAmount();

        /**
         * Возвращает количество проанализированных задач.
         */
        Instant getAnalyzed();

        /**
         * Возвращает количество просроченных задач.
         */
        long getOverdue();

        /**
         * Возвращает количество заблокированных задач.
         */
        long getBlocked();
    }

    @Query("""
        select t.aiStatus as state, count(t) as amount, max(t.aiAnalyzedAt) as analyzed,
               sum(case when t.plannedEnd < :today and t.status not in ('ACCEPTED','COMPLETED')
                        then 1 else 0 end) as overdue,
               sum(case when t.status = 'BLOCKED' then 1 else 0 end) as blocked
        from Task t where t.projectId = :project group by t.aiStatus
        """)
    List<StateTotals> totals(UUID project, LocalDate today);

    /**
     * Проверяет наличие ресурса с указанным идентификатором в проекте.
     */
    boolean existsByProjectIdAndId(UUID projectId, UUID id);
}
