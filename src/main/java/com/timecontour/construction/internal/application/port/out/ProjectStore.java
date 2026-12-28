package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.Project;

import java.util.Optional;
import java.util.UUID;

public interface ProjectStore {

    Optional<Project> findById(UUID projectId);

    Optional<Project> findByCode(String code);

    <S extends Project> S save(S project);
}
