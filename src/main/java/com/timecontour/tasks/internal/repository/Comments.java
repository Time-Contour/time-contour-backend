package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.domain.TaskComment;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;

public interface Comments extends JpaRepository<TaskComment,UUID> {
    List<TaskComment> findByTaskIdOrderByCreatedAtDescIdDesc(UUID task, Pageable page);
    boolean existsByTaskId(UUID task);
    @Query(value="""
            select * from (select c.*, row_number() over(partition by task_id order by created_at desc,id) rn
            from task_comments c where task_id in (:ids)) recent where rn<=8 order by created_at desc,id
            """,nativeQuery=true)
    List<TaskComment> recent(Collection<UUID> ids);

    @Query("""
            select c.taskId as task, c.reportDate as dayOfReport, sum(c.completedVolumeDelta) as total
            from TaskComment c where c.taskId in :ids and c.reportDate between :start and :today
            and c.completedVolumeDelta is not null group by c.taskId,c.reportDate order by c.reportDate
            """)
    List<DailyTotal> output(Collection<UUID> ids,java.time.LocalDate start,java.time.LocalDate today);

    interface DailyTotal {
        UUID getTask();
        java.time.LocalDate getDayOfReport();
        java.math.BigDecimal getTotal();
    }
}
