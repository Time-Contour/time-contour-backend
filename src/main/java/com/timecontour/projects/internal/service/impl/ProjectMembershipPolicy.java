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
     * Возвращает роли, доступные текущему руководителю.
     */
    List<Role> roles(Team team) {
        if (team.admin()) {
            return List.of(Role.values());
        }
        return switch (team.role()) {
            case PROJECT_MANAGER -> List.of(FOREMAN, BRIGADIER, WORKER, DEPARTMENT_HEAD, DEPARTMENT_MEMBER);
            case FOREMAN -> List.of(BRIGADIER, WORKER);
            case BRIGADIER -> List.of(WORKER);
            case DEPARTMENT_HEAD -> List.of(DEPARTMENT_MEMBER);
            default -> List.of();
        };
    }

    /**
     * Определяет, может ли пользователь изменить выбранного участника.
     */
    boolean editable(Team team, TeamMember target) {
        return roles(team).contains(target.role()) && (team.admin() || team.manager() || team.owns(target));
    }

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    List<TeamMember> supervisors(Team team, Role role, UUID department) {
        allow(roles(team).contains(role));
        if (role == PROJECT_MANAGER) {
            return List.of();
        }
        require(department != null, "Выберите отдел.");
        require(team.department(department).construction() == role.construction(), "Выберите подходящий отдел.");
        return team.members().values().stream()
            .filter(m -> m.role() == role.supervisor())
            .filter(m -> m.role() == PROJECT_MANAGER || department.equals(m.departmentId()))
            .filter(m -> team.admin() || team.manager() || team.owns(m)).toList();
    }

    /**
     * Проверяет допустимость сочетания роли, отдела и руководителя с учётом полномочий пользователя и структуры проекта.
     */
    void validate(Team team, UUID user, Role role, UUID department, UUID supervisor) {
        allow(roles(team).contains(role));
        if (role == PROJECT_MANAGER) {
            require(department == null && supervisor == null, "У руководителя нет вышестоящего участника.");
        } else {
            require(supervisors(team, role, department).stream()
                    .anyMatch(m -> m.id().equals(supervisor) && !m.userId().equals(user)),
                "Проверьте руководителя, отдел и подчинение.");
        }
    }
}
