package com.timecontour.construction.internal.projects.persistence;

import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.domain.ProjectRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID>, ProjectMemberStore {

    @EntityGraph(attributePaths = {"project", "department"})
    List<ProjectMember> findByUserIdOrderByProject_NameAsc(UUID userId);

    @EntityGraph(attributePaths = "project")
    List<ProjectMember> findByProjectId(UUID projectId);

    @EntityGraph(attributePaths = "department")
    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    @Query("""
            select member.role
            from ProjectMember member
            where member.project.id = :projectId
              and member.userId = :userId
            """)
    Optional<ProjectRole> findRoleByProjectIdAndUserId(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId
    );

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ProjectMember member where member.userId = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);
}
