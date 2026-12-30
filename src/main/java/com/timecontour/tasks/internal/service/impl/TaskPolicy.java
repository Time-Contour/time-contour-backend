package com.timecontour.tasks.internal.service.impl;

import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.tasks.internal.entity.Task;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import static com.timecontour.projects.api.Role.*;

@Component
class TaskPolicy {
    /**
     * Проверяет право пользователя на чтение задачи.
     */
    boolean reads(Team team, Task task) {
        return team.admin() || leads(team, task) || related(team, task);
    }

    /**
     * Проверяет, относится ли задача к иерархии подчинения пользователя.
     */
    private boolean related(Team team, Task task) {
        UUID id = task.getAssigneeMemberId();
        return id != null && team.owns(team.members().get(id));
    }

    /**
     * Проверяет, руководит ли пользователь проектом или отделом.
     */
    private boolean leads(Team team, Task task) {
        if (!team.leads(task.getDepartmentId())) {
            return false;
        }
        return team.role() != FOREMAN || task.getAssigneeMemberId() == null || related(team, task);
    }

    /**
     * Проверяет право пользователя назначать исполнителя задачи.
     */
    boolean canAssign(Team team, Task task) {
        return team.admin() || leads(team, task) || team.role() == BRIGADIER && related(team, task);
    }

    /**
     * Проверяет, может ли участник быть назначен на задачу.
     */
    boolean candidate(Team team, Task task, TeamMember candidate) {
        if (team.manager() && candidate.role() != FOREMAN && candidate.role() != DEPARTMENT_HEAD) {
            return false;
        }
        return task.getDepartmentId().equals(candidate.departmentId()) && canAssign(team, task)
            && (team.admin() || team.manager() || team.owns(candidate))
            && (team.role() != FOREMAN || team.admin() || candidate.role() == BRIGADIER || candidate.role() == WORKER)
            && (team.role() != BRIGADIER || team.admin() || candidate.role() == WORKER);
    }

    /**
     * Определяет действия с задачей, доступные текущему участнику проекта.
     */
    Set<String> actions(Team team, Task task) {
        Set<String> actions = new HashSet<>();
        boolean leadsDepartment = leads(team, task);
        if (canAssign(team, task)) {
            actions.add("assign");
        }
        if (leadsDepartment || related(team, task)) {
            actions.add("comment");
        }
        if (leadsDepartment) {
            actions.add("edit");
            actions.add("status");
        }
        return actions;
    }
}
