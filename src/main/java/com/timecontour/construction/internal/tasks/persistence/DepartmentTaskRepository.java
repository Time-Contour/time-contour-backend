package com.timecontour.construction.internal.tasks.persistence;

import com.timecontour.construction.internal.tasks.application.port.out.DepartmentTaskStore;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentTaskRepository extends JpaRepository<DepartmentTask, UUID>, DepartmentTaskStore {
    @EntityGraph(attributePaths = {"department", "workItems"})
    List<DepartmentTask> findByProjectIdOrderByDueDateAsc(UUID projectId);

    @EntityGraph(attributePaths = {"department", "workItems"})
    Optional<DepartmentTask> findByIdAndProjectId(UUID id, UUID projectId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update DepartmentTask task set task.assigneeUserId = null, task.version = task.version + 1 where task.assigneeUserId = :userId")
    int clearAssignees(@Param("userId") UUID userId);
}
