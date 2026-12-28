package com.timecontour.construction.internal.tasks.application.port.out;

import com.timecontour.construction.internal.tasks.domain.DepartmentTask;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentTaskStore {

    List<DepartmentTask> findByProjectIdOrderByDueDateAsc(UUID projectId);

    Optional<DepartmentTask> findByIdAndProjectId(UUID taskId, UUID projectId);

    <S extends DepartmentTask> S save(S task);

    <S extends DepartmentTask> S saveAndFlush(S task);

    int clearAssignees(UUID userId);
}
