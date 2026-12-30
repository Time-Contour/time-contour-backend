package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.dto.TeamDepartment;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.UUID;

public record OrganizationTree(List<MemberView> members, List<TeamDepartment> departments, List<Role> roles,
                               boolean manageDepartments, boolean admin, UUID memberId, int pageSize) {
}
