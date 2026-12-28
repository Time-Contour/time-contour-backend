package com.timecontour.construction.internal.projects.dto;

import com.timecontour.construction.internal.projects.domain.ProjectRole;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ProjectMemberCreateRequest(
        @NotNull UUID userId,
        @NotNull ProjectRole role,
        UUID departmentId
) {
}