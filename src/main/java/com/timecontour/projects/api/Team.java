package com.timecontour.projects.api;

import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.api.dto.TeamMember;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.require;

/**
 * Загруженные сведения об участниках проекта и правах текущего пользователя.
 */
public record Team(UUID projectId, String name, String timezone, List<TeamDepartment> departments,
                   Map<UUID, TeamMember> members, TeamMember actor, boolean admin) {

    private static final int MAX_REPORTING_DEPTH = 4;

    /**
     * Находит отдел в выбранном проекте.
     */
    public TeamDepartment department(UUID departmentId) {
        for (TeamDepartment department : departments) {
            if (department.id().equals(departmentId)) {
                return department;
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Выберите отдел этого проекта.");
    }

    /**
     * Находит участника выбранного проекта или отклоняет запрос.
     */
    public TeamMember member(UUID memberId) {
        require(memberId != null && members.containsKey(memberId), "Выберите участника этого проекта.");
        return members.get(memberId);
    }

    /**
     * Возвращает проектную роль пользователя; администратор может не состоять в проекте.
     */
    public Role role() {
        return actor == null ? null : actor.role();
    }

    /**
     * Проверяет, является ли пользователь руководителем проекта.
     */
    public boolean manager() {
        return role() == PROJECT_MANAGER;
    }

    /**
     * Проверяет, является ли участник самим пользователем или его подчинённым по иерархии.
     */
    public boolean owns(TeamMember target) {
        if (target == null || actor == null) {
            return false;
        }
        TeamMember current = target;
        for (int level = 0; level < MAX_REPORTING_DEPTH && current != null; level++) {
            if (actor.id().equals(current.id())) {
                return true;
            }
            UUID supervisorId = current.supervisorMemberId();
            if (supervisorId == null) {
                return false;
            }
            current = members.get(supervisorId);
        }
        return false;
    }

    /**
     * Проверяет, управляет ли пользователь проектом или указанным отделом.
     */
    public boolean leads(UUID departmentId) {
        if (manager()) {
            return true;
        }
        if (role() != FOREMAN && role() != DEPARTMENT_HEAD) {
            return false;
        }
        return departmentId.equals(actor.departmentId());
    }
}
