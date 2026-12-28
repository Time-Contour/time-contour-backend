package com.timecontour.construction.internal.projects.application.port.out;

import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.domain.ProjectRole;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberStore {

    List<ProjectMember> findByUserIdOrderByProject_NameAsc(UUID userId);

    List<ProjectMember> findByProjectId(UUID projectId);

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectRole> findRoleByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    int deleteAllByUserId(UUID userId);

    <S extends ProjectMember> S save(S member);

    <S extends ProjectMember> S saveAndFlush(S member);
}
