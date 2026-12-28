package com.timecontour.construction.internal.tasks.application.port.in;

import com.timecontour.construction.internal.tasks.dto.DepartmentTaskCreateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskUpdateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;

import java.util.List;
import java.util.UUID;

public interface DepartmentTaskUseCases {

    List<DepartmentTaskView> listDepartmentTasks(UUID projectId);

    DepartmentTaskView createDepartmentTask(UUID projectId, UUID actorId, DepartmentTaskCreateRequest request);

    DepartmentTaskView updateDepartmentTask(
            UUID projectId,
            UUID taskId,
            UUID actorId,
            DepartmentTaskUpdateRequest request
    );
}
