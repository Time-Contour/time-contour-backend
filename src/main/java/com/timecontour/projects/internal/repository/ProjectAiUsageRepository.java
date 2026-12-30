package com.timecontour.projects.internal.repository;

import com.timecontour.projects.internal.entity.ProjectAiUsage;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAiUsageRepository extends JpaRepository<ProjectAiUsage, UUID> {
}
