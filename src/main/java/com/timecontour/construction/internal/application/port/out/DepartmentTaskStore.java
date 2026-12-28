package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.DepartmentTask;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentTaskStore {

    List<DepartmentTask> findByProjectIdOrderByDueDateAsc(UUID projectId);

    Optional<DepartmentTask> findByIdAndProjectId(UUID taskId, UUID projectId);

    DepartmentTask save(DepartmentTask task);

    DepartmentTask saveAndFlush(DepartmentTask task);

    int clearAssignees(UUID userId);
}
