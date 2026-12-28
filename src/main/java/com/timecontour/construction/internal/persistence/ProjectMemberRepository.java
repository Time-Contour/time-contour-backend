package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.domain.ProjectMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
    @EntityGraph(attributePaths = "project")
    List<ProjectMember> findByUserIdOrderByProject_NameAsc(UUID userId);

    @EntityGraph(attributePaths = "project")
    List<ProjectMember> findByProjectId(UUID projectId);

    @EntityGraph(attributePaths = "department")
    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);
}
