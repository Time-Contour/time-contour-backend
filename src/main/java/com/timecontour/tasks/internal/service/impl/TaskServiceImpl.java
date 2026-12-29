package com.timecontour.tasks.internal.service.impl;

import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.api.TaskAssigned;
import com.timecontour.tasks.internal.dto.TaskAssignmentRequest;
import com.timecontour.tasks.internal.dto.TaskCommentRequest;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;
import com.timecontour.tasks.internal.dto.TaskReviewRequest;
import com.timecontour.tasks.internal.dto.TaskStatusRequest;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import com.timecontour.tasks.internal.entity.TaskRelation;
import com.timecontour.tasks.internal.repository.TaskCommentRepository;
import com.timecontour.tasks.internal.repository.TaskRelationRepository;
import com.timecontour.tasks.internal.repository.TaskRepository;
import com.timecontour.tasks.internal.service.TaskQuery;
import com.timecontour.tasks.internal.service.TaskService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.Optional;
import java.util.UUID;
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
    private final ProjectAccess access;
    private final TaskQuery query;
    private final TaskPolicy policy;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /**
     * Prevents membership changes while dependent tasks are still assigned.
     */
    @EventListener
    public void checkTransfer(BeforeTransfer event) {
        conflict(event.memberId() != null ? !taskRepository.existsByAssigneeMemberId(event.memberId())
            : !taskRepository.existsByDepartmentId(event.departmentId()), "Сначала переназначьте задачи.");
    }

    /**
     * Loads the task and checks whether the actor may perform the requested action.
     */
    private Task authorize(Team t, UUID task, String action) {
        Task row = query.readable(t, task);
        allow(policy.actions(t, row).contains(action));
        return row;
    }

    /**
     * Rejects updates based on an outdated entity version.
     */
    private void checkVersion(Task row, Long version) {
        conflict(version != null && version == row.getVersion(), "Задача изменилась. Обновите страницу.");
    }

    /**
     * Creates the requested resource after validating its input and permissions.
     */
    @Transactional
    public UUID create(UUID user, UUID id, TaskInput input) {
        Team t = access.write(id, user);
        allow(t.leads(input.departmentId()));
        Task row = new Task(id, clock.instant());
        row.plan(input, t.department(input.departmentId()).construction(), clock.instant(), ZoneId.of(t.timezone()));
        taskRepository.save(row);
        assign(t, row, input.assigneeMemberId());
        if (input.relatedIds() != null) {
            for (UUID link : input.relatedIds()) {
                connect(t, row, link, true);
            }
        }
        return row.getId();
    }

    /**
     * Applies the validated update with authorization and version checks.
     */
    public void update(UUID user, UUID id, UUID task, TaskInput input) {
        Team t = access.write(id, user);
        Task row = authorize(t, task, "edit");
        checkVersion(row, input.version());
        allow(t.leads(input.departmentId()));
        boolean construction = t.department(input.departmentId()).construction();
        require(t.department(row.getDepartmentId()).construction() == construction, "Типы отделов не совпадают.");
        row.plan(input, construction, clock.instant(), ZoneId.of(t.timezone()));
        assign(t, row, input.assigneeMemberId());
    }

    /**
     * Removes a resource after checking permissions and dependent data.
     */
    public void delete(UUID user, UUID id, UUID task) {
        Team t = access.write(id, user);
        Task row = authorize(t, task, "edit");
        conflict(taskRelationRepository.touching(List.of(task)).isEmpty() && !taskCommentRepository.existsByTaskId(task),
            "Сохраните историю. У задачи есть связи или комментарии.");
        taskRepository.delete(row);
    }

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    public void assign(UUID user, UUID id, UUID task, TaskAssignmentRequest input) {
        Team t = access.write(id, user);
        Task row = authorize(t, task, "assign");
        checkVersion(row, input.version());
        allow(input.assigneeMemberId() != null || t.admin() || t.leads(row.getDepartmentId()));
        assign(t, row, input.assigneeMemberId());
    }

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    private void assign(Team t, Task row, UUID member) {
        if (member != null && !Objects.equals(member, row.getAssigneeMemberId())) {
            allow(policy.candidate(t, row, t.member(member)));
        } else if (member != null) {
            require(row.getDepartmentId().equals(t.member(member).departmentId()), "Исполнитель из другого отдела.");
        }
        if (Objects.equals(member, row.getAssigneeMemberId())) {
            return;
        }
        row.assign(member, clock.instant());
        if (member != null) {
            events.publishEvent(new TaskAssigned(UUID.randomUUID(), t.projectId(),
                row.getId(), t.member(member).userId(), clock.instant()));
        }
    }

    /**
     * Checks whether the supplied values describe the same resource.
     */
    private static boolean same(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    /**
     * Records an idempotent task comment and any valid shift progress.
     */
    public UUID comment(UUID user, UUID id, UUID task, TaskCommentRequest input) {
        Team t = access.write(id, user);
        Task row = authorize(t, task, "comment");
        UUID key = UUID.nameUUIDFromBytes((user + ":" + task + ":" + input.requestId()).getBytes(StandardCharsets.UTF_8));
        Optional<TaskComment> previous = taskCommentRepository.findById(key);
        if (previous.isPresent()) {
            TaskComment c = previous.get();
            conflict(c.getTaskId().equals(task) && c.getAuthorUserId().equals(user) && c.getText().equals(input.text().strip())
                && Objects.equals(c.getWorkerCount(), input.workerCount())
                && Objects.equals(c.getDowntimeReason(), input.downtimeReason())
                && (input.reportDate() == null || input.reportDate().equals(c.getReportDate()))
                && same(c.getCompletedVolumeDelta(), input.completedVolumeDelta())
                && same(c.getDowntimeHours(), input.downtimeHours()), "Этот запрос уже выполнен с другими данными.");
            return key;
        }
        LocalDate date = input.reportDate();
        if (input.completedVolumeDelta() != null) {
            allow(policy.actions(t, row).contains("progress"));
            LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(t.timezone())));
            if (date == null) {
                date = today;
            }
            require(!date.isAfter(today), "Дата смены в будущем.");
            row.recordProgress(input.completedVolumeDelta(), date, clock.instant());
        } else {
            require(date == null && input.workerCount() == null && input.downtimeHours() == null && input.downtimeReason() == null,
                "Для данных смены укажите объём.");
            row.changed(clock.instant());
        }
        taskCommentRepository.save(new TaskComment(key, task, user, input, clock.instant(), date));
        return key;
    }

    /**
     * Creates a validated relationship between two tasks.
     */
    public void link(UUID user, UUID id, UUID task, TaskRelationRequest input) {
        Team t = access.write(id, user);
        connect(t, authorize(t, task, "edit"), input.relatedTaskId(), true);
    }

    /**
     * Removes the specified task relationship.
     */
    public void unlink(UUID user, UUID id, UUID task, UUID other) {
        Team t = access.write(id, user);
        connect(t, authorize(t, task, "edit"), other, false);
    }

    /**
     * Validates and persists a relationship between two distinct tasks.
     */
    private void connect(Team t, Task row, UUID other, boolean add) {
        require(!row.getId().equals(other), "Задача не может ссылаться на себя.");
        Task target = query.readable(t, other);
        TaskRelation edge = new TaskRelation(row.getId(), other);
        Optional<TaskRelation> prev = taskRelationRepository.findByTaskIdAndRelatedTaskId(edge.getTaskId(), edge.getRelatedTaskId());
        if (add) {
            conflict(prev.isEmpty(), "Связь уже существует.");
            taskRelationRepository.save(edge);
        } else {
            taskRelationRepository.delete(prev.orElseThrow(Checks::missing));
        }
        row.changed(clock.instant());
        target.changed(clock.instant());
    }

    /**
     * Validates and applies the requested status transition.
     */
    public void status(UUID user, UUID id, UUID task, TaskStatusRequest input) {
        Team t = access.write(id, user);
        Task row = authorize(t, task, "status");
        checkVersion(row, input.version());
        row.ordinaryStatus(input.status(), input.blockedReason(), input.expectedCompletionDate(), clock.instant(), ZoneId.of(t.timezone()));
    }

    /**
     * Submits completed work for review.
     */
    public void submit(UUID user, UUID id, UUID task) {
        authorize(access.write(id, user), task, "submit").review("submit", null, clock.instant());
    }

    /**
     * Accepts completed construction work after checking the review permissions.
     */
    public void accept(UUID user, UUID id, UUID task) {
        authorize(access.write(id, user), task, "review").review("accept", null, clock.instant());
    }

    /**
     * Returns work for correction with the review comment.
     */
    public void revise(UUID user, UUID id, UUID task, TaskReviewRequest input) {
        authorize(access.write(id, user), task, "review").review("return", input.comment(), clock.instant());
    }
}
