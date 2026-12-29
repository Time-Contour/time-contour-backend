package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.domain.TaskRelation;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface Relations extends JpaRepository<TaskRelation,UUID> {
    @Query("select r from TaskRelation r where r.taskId in :ids or r.relatedTaskId in :ids")
    List<TaskRelation> touching(Collection<UUID> ids);
    Optional<TaskRelation> findByTaskIdAndRelatedTaskId(UUID a,UUID b);
}
