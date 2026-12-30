package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.Role;
import jakarta.validation.constraints.*;

import java.util.UUID;

public record MemberAssignmentRequest(@NotNull UUID userId, @NotNull Role role, UUID departmentId,
                                      UUID supervisorMemberId) {
}
