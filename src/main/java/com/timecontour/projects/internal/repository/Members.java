package com.timecontour.projects.internal.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import com.timecontour.projects.internal.entity.ProjectMember;

public interface Members extends JpaRepository<ProjectMember,UUID> {
    List<ProjectMember> findByProjectId(UUID id);
    List<ProjectMember> findByUserId(UUID id);
    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);
}
