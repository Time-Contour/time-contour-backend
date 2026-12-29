package com.timecontour.tasks.internal.service.impl;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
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
    private final ProjectAccess access;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final TaskPolicy policy;

    /**
     * Проверяет номер страницы, отсчитываемый от нуля, и формирует запрос с ограниченным размером страницы.
     */
    static Pageable page(Integer number) {
        require(number == null || number >= 0 && number < 100000, "Проверьте номер страницы.");
        return PageRequest.of(number == null ? 0 : number, 20);
    }

    /**
     * Находит запрошенную страницу задач, доступных текущему участнику проекта.
     */
    @Override
    public TaskFeed list(UUID user, UUID id, UUID departmentId, String status, String q, Boolean mine, Integer page) {
        Team team = access.read(id, user);
        if (departmentId != null) {
            team.department(departmentId);
        }

        Specification<Task> specification = visibleTasks(team, Boolean.TRUE.equals(mine));
        if (departmentId != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("departmentId"), departmentId));
        }
        if (status != null && !status.isBlank()) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }
        if (q != null && !q.isBlank()) {
            String search = q.strip().toLowerCase(Locale.ROOT);
            specification = specification.and((root, query, builder) -> builder.gt(
                builder.locate(builder.lower(builder.concat(root.get("code"), root.get("title"))), search), 0));
        }

        Pageable pageable = PageRequest.of(page(page).getPageNumber(), 20, Sort.by("plannedEnd", "id"));
        Page<Task> result = taskRepository.findAll(specification, pageable);
        List<TaskView> items = result.stream().map(task -> view(team, task)).toList();
        List<UUID> creatableDepartments = team.departments().stream()
            .map(TeamDepartment::id)
            .filter(team::leads)
            .toList();
        return new TaskFeed(items, result.getTotalElements(), creatableDepartments);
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
    private TaskView view(Team t, Task task) {
        return TaskMapper.of(task, policy.actions(t, task));
    }

    /**
     * Загружает задачу указанного проекта и проверяет право на чтение.
     */
    public Task readable(Team t, UUID task) {
        Task row = taskRepository.findByProjectIdAndId(t.projectId(), task).orElseThrow(Checks::missing);
        allow(policy.reads(t, row));
        return row;
    }

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    public TaskDetail detail(UUID user, UUID id, UUID task) {
        Team t = access.read(id, user);
        Task row = readable(t, task);
        List<UUID> ids = taskRelationRepository.touching(List.of(task)).stream()
            .map(e -> task.equals(e.getTaskId()) ? e.getRelatedTaskId() : e.getTaskId()).toList();
        List<TaskView> related = taskRepository.findAllById(ids).stream().filter(n -> id.equals(n.getProjectId()) && policy.reads(t, n))
            .map(n -> view(t, n)).toList();
        List<UUID> candidates = t.members().values().stream().filter(m -> policy.candidate(t, row, m)).map(TeamMember::id).toList();
        return new TaskDetail(view(t, row), related, candidates);
    }

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    public List<TaskCommentView> comments(UUID user, UUID id, UUID task, Integer page) {
        readable(access.read(id, user), task);
        return taskCommentRepository.findByTaskIdOrderByCreatedAtDescIdDesc(task, page(page)).stream().map(TaskMapper::of).toList();
    }
}
