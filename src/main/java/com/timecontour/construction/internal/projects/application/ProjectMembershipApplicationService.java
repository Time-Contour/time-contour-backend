package com.timecontour.construction.internal.projects.application;

import com.timecontour.construction.internal.application.AuditLogService;
import com.timecontour.construction.internal.application.ConstructionConflictException;
import com.timecontour.construction.internal.application.ConstructionNotFoundException;
import com.timecontour.construction.internal.application.ConstructionValidationException;
import com.timecontour.construction.internal.projects.application.port.out.DepartmentStore;
import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.application.port.out.ProjectStore;
import com.timecontour.construction.internal.projects.domain.Department;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.domain.ProjectRole;
import com.timecontour.construction.internal.projects.dto.ProjectMemberCreateRequest;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.notifications.api.NotificationCommands;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@Transactional
public class ProjectMembershipApplicationService {
    private final ProjectStore projectStore;
    private final ProjectMemberStore projectMemberStore;
    private final DepartmentStore departmentStore;
    private final AuditLogService auditLogService;
    private final NotificationCommands notificationCommands;
    private final UserDirectory userDirectory;

    public ProjectMembershipApplicationService(ProjectStore projectStore,
                                                ProjectMemberStore projectMemberStore,
                                                DepartmentStore departmentStore,
                                                AuditLogService auditLogService,
                                                NotificationCommands notificationCommands,
                                                UserDirectory userDirectory) {
        this.projectStore = projectStore;
        this.projectMemberStore = projectMemberStore;
        this.departmentStore = departmentStore;
        this.auditLogService = auditLogService;
        this.notificationCommands = notificationCommands;
        this.userDirectory = userDirectory;
    }

    public void addMember(UUID projectId, UUID actorId, ProjectMemberCreateRequest request) {
        Project project = projectStore.findById(projectId)
                .orElseThrow(() -> new ConstructionNotFoundException("Проект не найден."));
        if (!userDirectory.exists(request.userId())) {
            throw new ConstructionValidationException("Пользователь не найден.");
        }
        if (projectMemberStore.existsByProjectIdAndUserId(projectId, request.userId())) {
            throw new ConstructionConflictException("Пользователь уже состоит в проекте.");
        }

        Department department = resolveDepartment(projectId, request);
        ProjectMember member = ProjectMember.builder()
                .project(project)
                .userId(request.userId())
                .role(request.role())
                .department(department)
                .build();
        try {
            projectMemberStore.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            throw new ConstructionConflictException("Пользователь уже состоит в проекте.", exception);
        }

        auditLogService.record(project, actorId, "PROJECT_MEMBER", member.getId(),
                "ADDED", request.role().name());
        notificationCommands.notifyUser(request.userId(),
                "Вас добавили в проект «" + project.getName() + "».", "success");
    }

    private Department resolveDepartment(UUID projectId, ProjectMemberCreateRequest request) {
        boolean departmentRole = request.role() == ProjectRole.DEPARTMENT_HEAD
                || request.role() == ProjectRole.DEPARTMENT_MEMBER;
        if (departmentRole && request.departmentId() == null) {
            throw new ConstructionValidationException("Для участника отдела необходимо выбрать отдел.");
        }
        if (!departmentRole && request.departmentId() != null) {
            throw new ConstructionValidationException("Для выбранной роли отдел не требуется.");
        }
        if (request.departmentId() == null) return null;
        return departmentStore.findByIdAndProjectId(request.departmentId(), projectId)
                .orElseThrow(() -> new ConstructionValidationException("Отдел не найден в выбранном проекте."));
    }
}