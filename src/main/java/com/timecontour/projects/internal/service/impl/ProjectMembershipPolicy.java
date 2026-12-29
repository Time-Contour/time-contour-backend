package com.timecontour.projects.internal.service.impl;

import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Component
class ProjectMembershipPolicy {
    /**
     * Returns the roles available to the acting manager.
     */
    List<Role> roles(Team t) {
        if (t.admin()) {
            return List.of(Role.values());
        }
        return switch (t.role()) {
            case PROJECT_MANAGER -> List.of(FOREMAN, BRIGADIER, WORKER, DEPARTMENT_HEAD, DEPARTMENT_MEMBER);
            case FOREMAN -> List.of(BRIGADIER, WORKER);
            case BRIGADIER -> List.of(WORKER);
            case DEPARTMENT_HEAD -> List.of(DEPARTMENT_MEMBER);
            default -> List.of();
        };
    }

    /**
     * Determines whether the actor may edit the selected member.
     */
    boolean editable(Team t, TeamMember target) {
        return roles(t).contains(target.role()) && (t.admin() || t.manager() || t.owns(target));
    }

    /**
     * Returns eligible supervisors for the selected department and role.
     */
    List<TeamMember> supervisors(Team t, Role role, UUID department) {
        allow(roles(t).contains(role));
        if (role == PROJECT_MANAGER) {
            return List.of();
        }
        require(department != null, "Выберите отдел.");
        require(t.department(department).construction() == role.construction(), "Выберите подходящий отдел.");
        return t.members().values().stream()
            .filter(m -> m.role() == role.supervisor())
            .filter(m -> m.role() == PROJECT_MANAGER || department.equals(m.departmentId()))
            .filter(m -> t.admin() || t.manager() || t.owns(m)).toList();
    }

    /**
     * Validates input against the applicable constraints.
     */
    void validate(Team t, UUID user, Role role, UUID department, UUID supervisor) {
        allow(roles(t).contains(role));
        if (role == PROJECT_MANAGER) {
            require(department == null && supervisor == null, "У руководителя нет вышестоящего участника.");
        } else {
            require(supervisors(t, role, department).stream()
                    .anyMatch(m -> m.id().equals(supervisor) && !m.userId().equals(user)),
                "Проверьте руководителя, отдел и подчинение.");
        }
    }
}
