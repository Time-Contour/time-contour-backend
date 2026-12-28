package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.domain.DepartmentTask;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentTaskRepository extends JpaRepository<DepartmentTask, UUID> {
    @EntityGraph(attributePaths = {"department", "workItems"})
    List<DepartmentTask> findByProjectIdOrderByDueDateAsc(UUID projectId);

    @EntityGraph(attributePaths = {"department", "workItems"})
    Optional<DepartmentTask> findByIdAndProjectId(UUID id, UUID projectId);
}
