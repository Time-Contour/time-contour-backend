package com.timecontour.tasks.internal.service.impl;

import com.timecontour.tasks.internal.entity.TaskStatus;

import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.api.TaskAssigned;
import com.timecontour.tasks.api.BeforeTaskDelete;
import com.timecontour.tasks.internal.dto.*;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import com.timecontour.tasks.internal.entity.TaskRelation;
import com.timecontour.tasks.internal.repository.TaskCommentRepository;
import com.timecontour.tasks.internal.repository.TaskRelationRepository;
import com.timecontour.tasks.internal.repository.TaskRepository;
import com.timecontour.tasks.internal.service.TaskQuery;
import com.timecontour.tasks.internal.service.TaskService;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.shared.Checks.*;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {
    private final ProjectAccess projectAccess;
    private final TaskQuery taskQuery;
    private final TaskPolicy taskPolicy;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Не позволяет удалить участника или отдел, на которые ещё назначены задачи.
     */
    @EventListener
    public void checkTransfer(BeforeTransfer event) {
        conflict(event.memberId() != null ? !taskRepository.existsByAssigneeMemberId(event.memberId())
            : !taskRepository.existsByDepartmentId(event.departmentId()), "Сначала переназначьте задачи.");
    }

    /**
     * Проверяет доступ к задаче и конкретному действию.
     */
    private Task authorize(Team team, UUID taskId, String action) {
        Task task = taskQuery.readable(team, taskId);
        allow(taskPolicy.actions(team, task).contains(action));
        return task;
    }

    /**
     * Отклоняет запись на основе устаревшей версии.
     */
    private void checkVersion(Task task, Long version) {
        conflict(version != null && version == task.getVersion(), "Задача изменилась. Обновите страницу.");
    }

    /**
     * Создаёт задачу в отделе, которым управляет текущий пользователь.
     */
    public UUID create(UUID userId, UUID projectId, TaskInput input) {
        Team team = projectAccess.write(projectId, userId);
        allow(team.leads(input.departmentId()));
        team.department(input.departmentId());
        Task task = new Task(projectId, clock.instant());
        task.plan(input, clock.instant());
        taskRepository.save(task);
        assign(team, task, input.assigneeMemberId());
        if (input.relatedIds() != null) {
            for (UUID relatedTaskId : input.relatedIds()) {
                connect(team, task, relatedTaskId, true);
            }
        }
        return task.getId();
    }

    /**
     * Сохраняет изменения задачи после проверки роли, отдела и версии.
     */
    public void update(UUID userId, UUID projectId, UUID taskId, TaskInput input) {
        Team team = projectAccess.write(projectId, userId);
        Task task = authorize(team, taskId, "edit");
        checkVersion(task, input.version());
        allow(team.leads(input.departmentId()));
        team.department(input.departmentId());
        task.plan(input, clock.instant());
        assign(team, task, input.assigneeMemberId());
    }

    /**
     * Не удаляет задачи, на которые ссылаются отчёты, связи или комментарии.
     */
    public void delete(UUID userId, UUID projectId, UUID taskId) {
        Team team = projectAccess.write(projectId, userId);
        Task task = authorize(team, taskId, "edit");
        conflict(taskRelationRepository.touching(List.of(taskId)).isEmpty() && !taskCommentRepository.existsByTaskId(taskId),
            "Сохраните историю. У задачи есть связи или комментарии.");
        eventPublisher.publishEvent(new BeforeTaskDelete(projectId, taskId));
        taskRepository.delete(task);
    }

    /**
     * Назначает исполнителя из доступных текущему пользователю участников.
     */
    public void assign(UUID userId, UUID projectId, UUID taskId, TaskAssignmentRequest input) {
        Team team = projectAccess.write(projectId, userId);
        Task task = authorize(team, taskId, "assign");
        checkVersion(task, input.version());
        allow(input.assigneeMemberId() != null || team.admin() || team.leads(task.getDepartmentId()));
        assign(team, task, input.assigneeMemberId());
    }

    /**
     * Проверяет назначение и публикует событие только при изменении исполнителя.
     */
    private void assign(Team team, Task task, UUID memberId) {
        if (memberId != null && !Objects.equals(memberId, task.getAssigneeMemberId())) {
            allow(taskPolicy.candidate(team, task, team.member(memberId)));
        } else if (memberId != null) {
            require(task.getDepartmentId().equals(team.member(memberId).departmentId()), "Исполнитель из другого отдела.");
        }
        if (Objects.equals(memberId, task.getAssigneeMemberId())) {
            return;
        }
        task.assign(memberId, clock.instant());
        if (memberId != null) {
            eventPublisher.publishEvent(new TaskAssigned(UUID.randomUUID(), team.projectId(),
                task.getId(), team.member(memberId).userId(), clock.instant()));
        }
    }

    /**
     * Идемпотентно создаёт текстовый комментарий и сбрасывает анализ задачи.
     */
    public UUID comment(UUID userId, UUID projectId, UUID taskId, TaskCommentRequest input) {
        Team team = projectAccess.write(projectId, userId);
        Task task = authorize(team, taskId, "comment");
        UUID commentId = UUID.nameUUIDFromBytes((userId + ":" + taskId + ":" + input.requestId()).getBytes(StandardCharsets.UTF_8));
        Optional<TaskComment> previous = taskCommentRepository.findById(commentId);
        if (previous.isPresent()) {
            TaskComment comment = previous.get();
            conflict(comment.getTaskId().equals(taskId) && comment.getAuthorUserId().equals(userId)
                && comment.getText().equals(input.text().strip()), "Запрос уже выполнен с другими данными.");
            return commentId;
        }
        taskCommentRepository.save(new TaskComment(commentId, taskId, userId, input.text(), clock.instant()));
        task.changed(clock.instant());
        return commentId;
    }

    /**
     * Создаёт связь двух доступных задач проекта.
     */
    public void link(UUID userId, UUID projectId, UUID taskId, TaskRelationRequest input) {
        Team team = projectAccess.write(projectId, userId);
        connect(team, authorize(team, taskId, "edit"), input.relatedTaskId(), true);
    }

    /**
     * Удаляет указанную связь задач.
     */
    public void unlink(UUID userId, UUID projectId, UUID taskId, UUID relatedTaskId) {
        Team team = projectAccess.write(projectId, userId);
        connect(team, authorize(team, taskId, "edit"), relatedTaskId, false);
    }

    /**
     * Сохраняет изменение графа и сбрасывает анализ обеих затронутых задач.
     */
    private void connect(Team team, Task task, UUID relatedTaskId, boolean add) {
        require(!task.getId().equals(relatedTaskId), "Задача не может ссылаться на себя.");
        Task relatedTask = taskQuery.readable(team, relatedTaskId);
        TaskRelation relation = new TaskRelation(task.getId(), relatedTaskId);
        Optional<TaskRelation> previous = taskRelationRepository.findByTaskIdAndRelatedTaskId(
            relation.getTaskId(), relation.getRelatedTaskId());
        if (add) {
            conflict(previous.isEmpty(), "Связь уже существует.");
            taskRelationRepository.save(relation);
        } else {
            taskRelationRepository.delete(previous.orElseThrow(Checks::missing));
        }
        task.changed(clock.instant());
        relatedTask.changed(clock.instant());
    }

    /**
     * Меняет статус только руководитель проекта или руководитель соответствующего отдела.
     */
    public void status(UUID userId, UUID projectId, UUID taskId, TaskStatusRequest input) {
        Team team = projectAccess.write(projectId, userId);
        Task task = authorize(team, taskId, "status");
        checkVersion(task, input.version());
        task.changeStatus(TaskStatus.parse(input.status()), clock.instant());
    }

    /**
     * Совместимость с прежним маршрутом передачи на проверку.
     */
    public void submit(UUID userId, UUID projectId, UUID taskId) {
        authorize(projectAccess.write(projectId, userId), taskId, "status").changeStatus(TaskStatus.ON_REVIEW, clock.instant());
    }

    /**
     * Совместимость с прежним маршрутом приёмки.
     */
    public void accept(UUID userId, UUID projectId, UUID taskId) {
        authorize(projectAccess.write(projectId, userId), taskId, "status").changeStatus(TaskStatus.ACCEPTED, clock.instant());
    }

    /**
     * Возвращает задачу в работу; замечание хранится как комментарий.
     */
    public void revise(UUID userId, UUID projectId, UUID taskId, TaskReviewRequest input) {
        Task task = authorize(projectAccess.write(projectId, userId), taskId, "status");
        task.changeStatus(TaskStatus.IN_PROGRESS, clock.instant());
        taskCommentRepository.save(new TaskComment(UUID.randomUUID(), taskId, userId, input.comment(), clock.instant()));
        task.changed(clock.instant());
    }
}
