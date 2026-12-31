package com.timecontour.tasks.internal.service.impl;

import com.timecontour.tasks.internal.entity.TaskStatus;

import com.timecontour.shared.PageResult;
import com.timecontour.shared.Pagination;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.dto.TaskStatusTotals;
import com.timecontour.tasks.internal.dto.TaskView;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.mapper.TaskMapper;
import com.timecontour.tasks.internal.repository.TaskCommentRepository;
import com.timecontour.tasks.internal.repository.TaskRelationRepository;
import com.timecontour.tasks.internal.repository.TaskRepository;
import com.timecontour.tasks.internal.service.TaskQuery;
import jakarta.persistence.criteria.Predicate;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TaskQueryImpl implements TaskQuery {
    private final ProjectAccess projectAccess;
    private final TaskMapper taskMapper;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final TaskPolicy taskPolicy;
    private final Pagination pagination;

    /**
     * Находит запрошенную страницу задач, доступных текущему участнику проекта.
     */
    @Override
    public TaskFeed list(UUID user, UUID id, UUID departmentId, String status, String q, Boolean mine, Integer page) {
        Team team = projectAccess.read(id, user);
        if (departmentId != null) {
            team.department(departmentId);
        }

        Specification<Task> specification = visibleTasks(team, Boolean.TRUE.equals(mine));
        if (departmentId != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("departmentId"), departmentId));
        }
        if (status != null && !status.isBlank()) {
            TaskStatus taskStatus = TaskStatus.parse(status);
            specification = specification.and((root, query, builder) -> builder.equal(root.get("status"), taskStatus));
        }
        if (q != null && !q.isBlank()) {
            String search = q.strip().toLowerCase(Locale.ROOT);
            specification = specification.and((root, query, builder) -> builder.gt(
                builder.locate(builder.lower(builder.concat(root.get("code"), root.get("title"))), search), 0));
        }

        Pageable pageable = pagination.request(page, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<Task> result = taskRepository.findAll(specification, pageable);
        List<TaskView> items = result.stream().map(task -> view(team, task)).toList();
        List<UUID> creatableDepartments = team.departments().stream()
            .map(TeamDepartment::id)
            .filter(team::leads)
            .toList();
        return new TaskFeed(items, result.getTotalElements(), creatableDepartments);
    }

    /** Подсчитывает все доступные задачи независимо от размера страницы. */
    @Override
    public TaskStatusTotals summary(UUID userId, UUID projectId) {
        Team team = projectAccess.read(projectId, userId);
        return taskRepository.statusTotals(visibleTasks(team, false));
    }

    /**
     * Применяет ограничения проекта и роли в SQL до разбиения на страницы.
     */
    private Specification<Task> visibleTasks(Team team, boolean onlyMine) {
        Specification<Task> project = (root, query, builder) -> builder.equal(root.get("projectId"), team.projectId());
        if (!onlyMine && (team.manager() || team.admin())) {
            return project;
        }

        List<UUID> allowedMembers = team.members().values().stream()
            .filter(member -> onlyMine ? member.equals(team.actor()) : team.owns(member))
            .map(TeamMember::id)
            .toList();
        return project.and((root, query, builder) -> {
            Predicate assigned = root.get("assigneeMemberId").in(allowedMembers);
            if (onlyMine) {
                return assigned;
            }
            if (team.role() == DEPARTMENT_HEAD) {
                return builder.equal(root.get("departmentId"), team.actor().departmentId());
            }
            if (team.role() == FOREMAN) {
                Predicate unassignedInDepartment = builder.and(
                    builder.isNull(root.get("assigneeMemberId")),
                    builder.equal(root.get("departmentId"), team.actor().departmentId()));
                return builder.or(assigned, unassignedInDepartment);
            }
            return assigned;
        });
    }

    /**
     * Преобразует сущность и разрешённые действия в DTO ответа.
     */
    private TaskView view(Team team, Task task) {
        return taskMapper.of(task, taskPolicy.actions(team, task));
    }

    /**
     * Загружает задачу указанного проекта и проверяет право на чтение.
     */
    public Task readable(Team team, UUID taskId) {
        Task taskEntity = taskRepository.findByProjectIdAndId(team.projectId(), taskId).orElseThrow(Checks::missing);
        allow(taskPolicy.reads(team, taskEntity));
        return taskEntity;
    }

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    public TaskDetail detail(UUID user, UUID id, UUID taskId) {
        Team team = projectAccess.read(id, user);
        Task taskEntity = readable(team, taskId);
        List<UUID> ids = taskRelationRepository.touching(List.of(taskId)).stream()
            .map(e -> taskId.equals(e.getTaskId()) ? e.getRelatedTaskId() : e.getTaskId()).toList();
        List<TaskView> related = taskRepository.findAllById(ids).stream().filter(n -> id.equals(n.getProjectId()) && taskPolicy.reads(team, n))
            .map(n -> view(team, n)).toList();
        List<UUID> candidates = team.members().values().stream().filter(m -> taskPolicy.candidate(team, taskEntity, m)).map(TeamMember::id).toList();
        return new TaskDetail(view(team, taskEntity), related, candidates);
    }

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    public PageResult<TaskCommentView> comments(UUID user, UUID id, UUID taskId, Integer page) {
        readable(projectAccess.read(id, user), taskId);
        return PageResult.from(taskCommentRepository.findByTaskIdOrderByCreatedAtDescIdDesc(taskId, pagination.request(page)).map(taskMapper::of));
    }
}
