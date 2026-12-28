package com.timecontour.construction.internal.tasks.application;

import com.timecontour.construction.internal.application.AuditLogService;
import com.timecontour.construction.internal.application.ConstructionContextLoader;
import com.timecontour.construction.internal.application.ConstructionNotFoundException;
import com.timecontour.construction.internal.application.ConstructionValidationException;
import com.timecontour.construction.internal.application.ConstructionViewMapper;
import com.timecontour.construction.internal.projects.application.ProjectMembershipPolicy;
import com.timecontour.construction.internal.projects.application.port.out.DepartmentStore;
import com.timecontour.construction.internal.projects.domain.Department;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.tasks.application.port.in.DepartmentTaskUseCases;
import com.timecontour.construction.internal.tasks.application.port.out.DepartmentTaskStore;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskCreateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskUpdateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import com.timecontour.construction.internal.works.application.port.out.WorkItemStore;
import com.timecontour.construction.internal.works.domain.WorkItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DepartmentTaskApplicationService implements DepartmentTaskUseCases {

    private final DepartmentStore departmentRepository;
    private final DepartmentTaskStore departmentTaskRepository;
    private final WorkItemStore workItemRepository;
    private final ConstructionContextLoader contextLoader;
    private final ConstructionViewMapper viewMapper;
    private final ProjectMembershipPolicy membershipPolicy;
    private final AuditLogService auditLogService;

    public DepartmentTaskApplicationService(
            DepartmentStore departmentRepository,
            DepartmentTaskStore departmentTaskRepository,
            WorkItemStore workItemRepository,
            ConstructionContextLoader contextLoader,
            ConstructionViewMapper viewMapper,
            ProjectMembershipPolicy membershipPolicy,
            AuditLogService auditLogService
    ) {
        this.departmentRepository = departmentRepository;
        this.departmentTaskRepository = departmentTaskRepository;
        this.workItemRepository = workItemRepository;
        this.contextLoader = contextLoader;
        this.viewMapper = viewMapper;
        this.membershipPolicy = membershipPolicy;
        this.auditLogService = auditLogService;
    }

    @Override
    public List<DepartmentTaskView> listDepartmentTasks(UUID projectId) {
        return contextLoader.load(projectId).tasks().stream()
                .map(viewMapper::toDepartmentTaskView)
                .toList();
    }

    @Transactional
    @Override
    public DepartmentTaskView createDepartmentTask(
            UUID projectId,
            UUID actorId,
            DepartmentTaskCreateRequest request
    ) {
        Project project = contextLoader.requireProject(projectId);
        Department department = departmentRepository.findByIdAndProjectId(request.departmentId(), projectId)
                .orElseThrow(() -> new ConstructionNotFoundException("Отдел не найден."));

        List<WorkItem> linkedWorks = workItemRepository.findAllById(request.workIds());
        long distinctWorkIds = request.workIds().stream().distinct().count();
        if (linkedWorks.size() != distinctWorkIds
                || linkedWorks.stream().anyMatch(work -> !work.getProject().getId().equals(projectId))) {
            throw new ConstructionValidationException("В списке есть работы из другого проекта или неизвестные работы.");
        }

        membershipPolicy.ensureMember(projectId, request.assigneeUserId());
        membershipPolicy.assertDepartmentHeadOwns(projectId, actorId, department);

        DepartmentTask task = DepartmentTask.builder()
                .project(project)
                .department(department)
                .title(request.title().strip())
                .description(trimToNull(request.description()))
                .dueDate(request.dueDate())
                .expectedReadyDate(request.expectedReadyDate())
                .status(DepartmentTaskStatus.OPEN)
                .assigneeUserId(request.assigneeUserId())
                .workItems(new HashSet<>(linkedWorks))
                .build();

        departmentTaskRepository.saveAndFlush(task);
        auditLogService.record(project, actorId, "DEPARTMENT_TASK", task.getId(), "CREATED", task.getTitle());
        return viewMapper.toDepartmentTaskView(task);
    }

    @Transactional
    @Override
    public DepartmentTaskView updateDepartmentTask(
            UUID projectId,
            UUID taskId,
            UUID actorId,
            DepartmentTaskUpdateRequest request
    ) {
        DepartmentTask task = departmentTaskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ConstructionNotFoundException("Задача отдела не найдена."));
        membershipPolicy.assertTaskAssigneeOrSupervisor(projectId, actorId, task);

        task.updateStatus(request.status(), request.expectedReadyDate(), request.blockerReason());

        departmentTaskRepository.save(task);
        auditLogService.record(
                task.getProject(),
                actorId,
                "DEPARTMENT_TASK",
                taskId,
                "STATUS_CHANGED",
                request.status().name()
        );
        return viewMapper.toDepartmentTaskView(task);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
