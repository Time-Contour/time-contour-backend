package com.timecontour.construction.internal.tasks.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DepartmentTaskCreateRequest(
        @NotNull UUID departmentId,
        @NotBlank @Size(max = 220) String title,
        @Size(max = 1200) String description,
        @NotNull LocalDate dueDate,
        LocalDate expectedReadyDate,
        UUID assigneeUserId,
        @NotEmpty List<UUID> workIds
) {
}
