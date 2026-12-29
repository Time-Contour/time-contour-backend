package com.timecontour.projects.internal.repository;

import com.timecontour.projects.internal.entity.ProjectMember;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
    /**
     * Finds records by project id.
     */
    List<ProjectMember> findByProjectId(UUID id);

    /**
     * Finds records by user id.
     */
    List<ProjectMember> findByUserId(UUID id);

    /**
     * Checks whether a record exists by project id and user id.
     */
    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);
}
