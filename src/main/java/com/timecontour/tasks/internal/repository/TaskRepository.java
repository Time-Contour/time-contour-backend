package com.timecontour.tasks.internal.repository;

import com.timecontour.shared.AiAnalysisStatus;

import com.timecontour.tasks.internal.entity.Task;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import org.springframework.data.jpa.repository.*;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {
    /**
     * Находит задачу по идентификатору только в пределах указанного проекта.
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
     * Выбирает задачи со статусом PENDING, наступившим сроком RETRY или истёкшим резервированием PROCESSING.
     */
    @Query("""
        select t from Task t where t.projectId = :project and
        (t.aiStatus = com.timecontour.shared.AiAnalysisStatus.PENDING
        or (t.aiStatus = com.timecontour.shared.AiAnalysisStatus.PROCESSING and t.aiLeaseUntil <= :now)
        or (t.aiStatus = com.timecontour.shared.AiAnalysisStatus.RETRY and t.aiNextAttemptAt <= :now))
        order by t.updatedAt, t.id
        """)
    List<Task> candidates(UUID project, Instant now);

    /**
     * Загружает задачи только указанного проекта одним запросом.
     */
    List<Task> findAllByProjectIdAndIdIn(UUID projectId, Collection<UUID> taskIds);

    interface StateTotals {
        /**
         * Возвращает состояние анализа.
         */
        AiAnalysisStatus getState();

        /**
         * Возвращает количество задач.
         */
        long getAmount();

        /**
         * Возвращает время последнего завершённого AI-анализа в группе задач.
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

    /**
     * Группирует задачи проекта по состоянию AI-анализа и подсчитывает просроченные и заблокированные задачи.
     *
     * @param project идентификатор проекта
     * @param today текущая календарная дата проекта
     * @return агрегированные показатели по каждому состоянию анализа
     */
    @Query("""
        select t.aiStatus as state, count(t) as amount, max(t.aiAnalyzedAt) as analyzed,
               sum(case when t.plannedEnd < :today and t.status not in (com.timecontour.tasks.internal.entity.TaskStatus.ACCEPTED, com.timecontour.tasks.internal.entity.TaskStatus.COMPLETED)
                        then 1 else 0 end) as overdue,
               sum(case when t.status = com.timecontour.tasks.internal.entity.TaskStatus.BLOCKED then 1 else 0 end) as blocked
        from Task t where t.projectId = :project group by t.aiStatus
        """)
    List<StateTotals> totals(UUID project, LocalDate today);

    /**
     * Проверяет существование задачи по идентификатору в указанном проекте.
     */
    boolean existsByProjectIdAndId(UUID projectId, UUID id);
}
