package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.entity.Task;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {
    /**
     * Finds records by project id and id.
     */
    Optional<Task> findByProjectIdAndId(UUID projectId, UUID id);

    /**
     * Checks whether a record exists by assignee member id.
     */
    boolean existsByAssigneeMemberId(UUID member);

    /**
     * Checks whether a record exists by department id.
     */
    boolean existsByDepartmentId(UUID department);

    /**
     * Returns the eligible candidates subject to the supplied filters.
     */
    @Query("""
        select t.id from Task t where t.projectId=:project and
        ((t.aiStatus='PENDING') or (t.aiStatus='PROCESSING' and t.aiLeaseUntil<=:now)
        or (t.aiNextAttemptAt<=:now and t.status not in ('ACCEPTED','COMPLETED')))
        order by t.updatedAt,t.id
        """)
    List<UUID> candidates(UUID project, Instant now, Pageable page);

    interface StateTotals {
        /**
         * Returns the state.
         */
        String getState();

        /**
         * Returns the amount.
         */
        long getAmount();

        /**
         * Returns the analyzed.
         */
        Instant getAnalyzed();

        /**
         * Returns the overdue.
         */
        long getOverdue();

        /**
         * Returns the blocked.
         */
        long getBlocked();
    }

    @Query("""
        select t.aiStatus as state, count(t) as amount, max(t.aiAnalyzedAt) as analyzed,
               sum(case when t.plannedEnd < :today and t.status not in ('ACCEPTED','COMPLETED','ON_REVIEW')
                        then 1 else 0 end) as overdue,
               sum(case when t.status = 'BLOCKED' then 1 else 0 end) as blocked
        from Task t where t.projectId = :project group by t.aiStatus
        """)
    List<StateTotals> totals(UUID project, LocalDate today);

    /**
     * Checks whether a record exists by project id and id.
     */
    boolean existsByProjectIdAndId(UUID projectId, UUID id);
}
