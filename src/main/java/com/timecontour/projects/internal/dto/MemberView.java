package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.Role;
import jakarta.validation.constraints.*;

import java.util.UUID;

public record MemberView(UUID id, UUID userId, String name, Role role, UUID departmentId, UUID supervisorMemberId,
                         boolean editable) {
}
