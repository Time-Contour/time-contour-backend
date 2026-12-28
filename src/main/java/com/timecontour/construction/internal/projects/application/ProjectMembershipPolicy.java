package com.timecontour.construction.internal.projects.application;

import com.timecontour.construction.internal.application.ConstructionForbiddenException;
import com.timecontour.construction.internal.application.ConstructionValidationException;
import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.domain.Department;
import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.domain.ProjectRole;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ProjectMembershipPolicy {

    private final ProjectMemberStore projectMemberRepository;

    public ProjectMembershipPolicy(ProjectMemberStore projectMemberRepository) {
        this.projectMemberRepository = projectMemberRepository;
    }

    public void ensureMember(UUID projectId, UUID userId) {
        if (userId != null && !projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ConstructionValidationException("Назначенный пользователь не состоит в проекте.");
        }
    }

    public void assertAssignedOrSupervisor(UUID projectId, UUID actorId, UUID assignedUserId) {
        if (actorId != null && actorId.equals(assignedUserId)) {
            return;
        }
        ProjectRole role = projectMemberRepository.findRoleByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ConstructionForbiddenException("Нет доступа к назначенной работе."));
        if (role != ProjectRole.PROJECT_MANAGER && role != ProjectRole.FOREMAN) {
            throw new ConstructionForbiddenException("Нет доступа к назначенной работе.");
        }
    }

    public void assertDepartmentHeadOwns(UUID projectId, UUID actorId, Department department) {
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ConstructionForbiddenException("Нет доступа к отделу."));
        if (member.getRole() == ProjectRole.DEPARTMENT_HEAD
                && (member.getDepartment() == null
                || !member.getDepartment().getId().equals(department.getId()))) {
            throw new ConstructionForbiddenException("Нельзя создавать задачи для другого отдела.");
        }
    }

    public void assertTaskAssigneeOrSupervisor(UUID projectId, UUID actorId, DepartmentTask task) {
        if (actorId != null && actorId.equals(task.getAssigneeUserId())) {
            return;
        }
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ConstructionForbiddenException("Нет доступа к задаче отдела."));
        if (member.getRole() != ProjectRole.PROJECT_MANAGER
                && member.getRole() != ProjectRole.FOREMAN
                && member.getRole() != ProjectRole.DEPARTMENT_HEAD) {
            throw new ConstructionForbiddenException("Нет доступа к задаче отдела.");
        }
        if (member.getRole() == ProjectRole.DEPARTMENT_HEAD
                && (member.getDepartment() == null
                || !member.getDepartment().getId().equals(task.getDepartment().getId()))) {
            throw new ConstructionForbiddenException("Задача относится к другому отделу.");
        }
    }
}
