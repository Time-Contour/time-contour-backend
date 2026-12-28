package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.domain.WorkItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkItemRepository extends JpaRepository<WorkItem, UUID> {
    @EntityGraph(attributePaths = "project")
    List<WorkItem> findByProjectIdOrderByPlanStartDateAsc(UUID projectId);

    @EntityGraph(attributePaths = "project")
    Optional<WorkItem> findByIdAndProjectId(UUID id, UUID projectId);

    Optional<WorkItem> findByProjectIdAndCode(UUID projectId, String code);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update WorkItem work set work.responsibleUserId = null where work.responsibleUserId = :userId")
    int clearResponsibleAssignments(@Param("userId") UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update WorkItem work set work.brigadierUserId = null where work.brigadierUserId = :userId")
    int clearBrigadierAssignments(@Param("userId") UUID userId);
}
