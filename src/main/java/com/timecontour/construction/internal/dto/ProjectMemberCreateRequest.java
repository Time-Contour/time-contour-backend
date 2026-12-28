package com.timecontour.construction.internal.dto;

import com.timecontour.construction.internal.domain.ProjectRole;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ProjectMemberCreateRequest(
        @NotNull UUID userId,
        @NotNull ProjectRole role,
        UUID departmentId
) {
}