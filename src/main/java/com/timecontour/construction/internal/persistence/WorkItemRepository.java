package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.domain.WorkItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkItemRepository extends JpaRepository<WorkItem, UUID> {
    @EntityGraph(attributePaths = "project")
    List<WorkItem> findByProjectIdOrderByPlanStartDateAsc(UUID projectId);

    @EntityGraph(attributePaths = "project")
    Optional<WorkItem> findByIdAndProjectId(UUID id, UUID projectId);

    Optional<WorkItem> findByProjectIdAndCode(UUID projectId, String code);
}
