package com.timecontour.construction.internal.dto;

import com.timecontour.construction.internal.domain.DepartmentTaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DepartmentTaskUpdateRequest(
        @NotNull DepartmentTaskStatus status,
        LocalDate expectedReadyDate,
        @Size(max = 500) String blockerReason
) {
}
