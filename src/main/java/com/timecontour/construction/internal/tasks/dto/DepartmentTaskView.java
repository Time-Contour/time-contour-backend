package com.timecontour.construction.internal.tasks.dto;

import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DepartmentTaskView(
        UUID id,
        UUID departmentId,
        String departmentName,
        String title,
        String description,
        LocalDate dueDate,
        LocalDate expectedReadyDate,
        DepartmentTaskStatus status,
        UUID assigneeUserId,
        String blockerReason,
        List<String> linkedWorkCodes
) {
}
