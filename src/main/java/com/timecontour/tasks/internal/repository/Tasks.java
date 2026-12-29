package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.entity.Task;
import java.util.*;
import java.time.Instant;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;

public interface Tasks extends JpaRepository<Task,UUID>, JpaSpecificationExecutor<Task> {
    Optional<Task> findByProjectIdAndId(UUID projectId, UUID id);
    boolean existsByAssigneeMemberId(UUID member);
    boolean existsByDepartmentId(UUID department);
    @Query("""
        select t.id from Task t where t.projectId=:project and
        ((t.aiStatus='PENDING') or (t.aiStatus='PROCESSING' and t.aiLeaseUntil<=:now)
        or (t.aiNextAttemptAt<=:now and t.status not in ('ACCEPTED','COMPLETED')))
        order by t.updatedAt,t.id
        """)
    List<UUID> candidates(UUID project,Instant now,Pageable page);

    interface StateTotals {
        String getState();
        long getAmount();
        Instant getAnalyzed();
        long getOverdue();
        long getBlocked();
    }

    @Query("""
            select t.aiStatus as state, count(t) as amount, max(t.aiAnalyzedAt) as analyzed,
                   sum(case when t.plannedEnd < :today and t.status not in ('ACCEPTED','COMPLETED','ON_REVIEW')
                            then 1 else 0 end) as overdue,
                   sum(case when t.status = 'BLOCKED' then 1 else 0 end) as blocked
            from Task t where t.projectId = :project group by t.aiStatus
            """)
    List<StateTotals> totals(UUID project, java.time.LocalDate today);

    boolean existsByProjectIdAndId(UUID projectId, UUID id);
}
