package com.timecontour.construction.internal.projects.persistence;

import com.timecontour.construction.internal.projects.application.port.out.ProjectStore;
import com.timecontour.construction.internal.projects.domain.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID>, ProjectStore {
    Optional<Project> findByCode(String code);
}
