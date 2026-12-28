package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.WorkDependency;

import java.util.List;
import java.util.UUID;

public interface WorkDependencyStore {

    List<WorkDependency> findByProjectId(UUID projectId);

    <S extends WorkDependency> S save(S dependency);
}
