package com.timecontour.projects.api.dto;

import com.timecontour.projects.api.Role;

import java.util.UUID;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public record TeamMember(UUID id, UUID userId, Role role, UUID departmentId, UUID supervisorMemberId) {
}
