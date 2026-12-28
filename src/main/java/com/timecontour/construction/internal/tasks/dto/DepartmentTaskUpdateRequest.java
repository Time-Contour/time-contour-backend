package com.timecontour.construction.internal.tasks.dto;

import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DepartmentTaskUpdateRequest(
        @NotNull DepartmentTaskStatus status,
        LocalDate expectedReadyDate,
        @Size(max = 500) String blockerReason
) {
}
