package com.timecontour.construction.internal.works.persistence;

import com.timecontour.construction.internal.works.application.port.out.WorkDependencyStore;
import com.timecontour.construction.internal.works.domain.WorkDependency;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WorkDependencyRepository extends JpaRepository<WorkDependency, UUID>, WorkDependencyStore {
    @EntityGraph(attributePaths = {"predecessor", "successor"})
    List<WorkDependency> findByProjectId(UUID projectId);
}
