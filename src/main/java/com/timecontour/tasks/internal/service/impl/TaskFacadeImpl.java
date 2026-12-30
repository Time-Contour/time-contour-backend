package com.timecontour.tasks.internal.service.impl;

import com.timecontour.shared.AiAnalysisStatus;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.dto.TaskAnalysisSummary;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskLink;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import com.timecontour.tasks.internal.config.TaskAnalysisProperties;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import com.timecontour.tasks.internal.entity.TaskRelation;
import com.timecontour.tasks.internal.mapper.TaskSnapshotMapper;
import com.timecontour.tasks.internal.repository.TaskCommentRepository;
import com.timecontour.tasks.internal.repository.TaskRelationRepository;
import com.timecontour.tasks.internal.repository.TaskRepository.StateTotals;
import com.timecontour.tasks.internal.repository.TaskRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class TaskFacadeImpl implements TaskFacade {
    private final TaskRepository taskRepository;
    private final TaskSnapshotMapper taskSnapshotMapper;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final ProjectAccess projectAccess;
    private final TaskPolicy taskPolicy;
    private final Clock clock;
    private final TaskAnalysisProperties taskAnalysisProperties;

    /**
     * Возвращает идентификаторы задач проекта, ожидающих анализа или готовых к повторному резервированию.
     */
    @Transactional(readOnly = true)
    public List<UUID> candidates(UUID projectId) {
        return taskRepository.candidates(projectId, clock.instant()).stream().map(Task::getId).toList();
    }

    /**
     * Собирает общий контекст проекта от зарезервированных задач и всех задач выбранных отчётов.
     * Обходит граф до заданной глубины; задачи отчётов включаются полностью, а идентификаторы не дублируются.
     *
     * @param projectId идентификатор проекта
     * @param reservedTaskIds идентификаторы зарезервированных задач
     * @param reportTaskIds идентификаторы задач из отчётов
     * @return стабильный список снимков задач с комментариями и связями
     */
    @Transactional(readOnly = true)
    public List<TaskSnapshot> contextSnapshots(UUID projectId, Collection<UUID> reservedTaskIds,
                                               Collection<UUID> reportTaskIds) {
        Set<UUID> includedTaskIds = new HashSet<>(reservedTaskIds);
        Set<UUID> frontier = new HashSet<>(reservedTaskIds);
        for (int depth = 0; depth < taskAnalysisProperties.maxGroupDepth() && !frontier.isEmpty(); depth++) {
            Set<UUID> next = new HashSet<>();
            for (TaskRelation relation : taskRelationRepository.touching(frontier)) {
                if (includedTaskIds.add(relation.getTaskId())) {
                    next.add(relation.getTaskId());
                }
                if (includedTaskIds.add(relation.getRelatedTaskId())) {
                    next.add(relation.getRelatedTaskId());
                }
            }
            frontier = next;
        }
        includedTaskIds.addAll(reportTaskIds);
        if (includedTaskIds.isEmpty()) {
            return List.of();
        }
        List<Task> tasks = taskRepository.findAllByProjectIdAndIdIn(projectId, includedTaskIds).stream()
            .sorted(Comparator.comparing(Task::getId)).toList();
        return snapshot(tasks);
    }

    /**
     * Загружает комментарии и связи всего контекста пакетно, без N+1.
     */
    private List<TaskSnapshot> snapshot(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return List.of();
        }
        Set<UUID> taskIds = tasks.stream().map(Task::getId).collect(Collectors.toSet());
        Map<UUID, SortedSet<UUID>> neighbors = new HashMap<>();
        for (TaskRelation relation : taskRelationRepository.touching(taskIds)) {
            UUID taskId = relation.getTaskId();
            UUID relatedTaskId = relation.getRelatedTaskId();
            if (taskIds.contains(taskId) && taskIds.contains(relatedTaskId)) {
                neighbors.computeIfAbsent(taskId, key -> new TreeSet<>()).add(relatedTaskId);
                neighbors.computeIfAbsent(relatedTaskId, key -> new TreeSet<>()).add(taskId);
            }
        }
        Map<UUID, List<TaskComment>> recentComments = taskCommentRepository.recent(taskIds, taskAnalysisProperties.recentComments())
            .stream()
            .collect(Collectors.groupingBy(TaskComment::getTaskId));

        List<TaskSnapshot> snapshots = new ArrayList<>();
        for (Task task : tasks) {
            UUID taskId = task.getId();
            List<TaskComment> comments = recentComments.getOrDefault(taskId, List.of());
            SortedSet<UUID> relatedTaskIds = neighbors.getOrDefault(taskId, Collections.emptySortedSet());
            snapshots.add(taskSnapshotMapper.toSnapshot(task, comments, relatedTaskIds));
        }
        return List.copyOf(snapshots);
    }

    /**
     * Резервирует только готовые к анализу задачи, не меняя состояние контекстных задач.
     */
    public TaskClaim claim(UUID projectId) {
        projectAccess.lock(projectId);
        Instant now = clock.instant();
        List<Task> reservedTasks = taskRepository.candidates(projectId, now).stream()
            .filter(task -> eligible(task, now)).toList();
        UUID claimToken = UUID.randomUUID();
        for (Task task : reservedTasks) {
            task.claim(claimToken, now, taskAnalysisProperties.leaseDuration());
        }
        return new TaskClaim(projectId, claimToken, reservedTasks.stream().map(Task::getId).toList());
    }

    /**
     * Проверяет готовность задачи к анализу. Исчерпанная или просроченная
     * последняя попытка завершается без повторного обращения к AI.
     */
    private boolean eligible(Task task, Instant now) {
        if (task.getAiStatus() == AiAnalysisStatus.FAILED || task.busy(now)) {
            return false;
        }
        if (task.getAiAttempts() >= taskAnalysisProperties.maxAttempts()) {
            task.fail(now, taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval());
            return false;
        }
        return switch (task.getAiStatus()) {
            case PENDING, PROCESSING -> true;
            case RETRY -> task.getAiNextAttemptAt() != null && !task.getAiNextAttemptAt().isAfter(now);
            default -> false;
        };
    }

    /**
     * Загружает задачи проекта, маркер резервирования которых соответствует указанному пакету.
     */
    private List<Task> owned(TaskClaim claim) {
        if (claim.reservedTaskIds().isEmpty()) {
            return List.of();
        }
        return taskRepository.findAllByProjectIdAndIdIn(claim.projectId(), claim.reservedTaskIds()).stream()
            .filter(task -> claim.claimToken().equals(task.getAiClaimToken())).toList();
    }

    /**
     * Проверяет все резервирования задач, не меняя их статус до общей проверки контекста.
     */
    public boolean isCurrent(TaskClaim claim, Instant now) {
        projectAccess.lock(claim.projectId());
        List<Task> reservedTasks = owned(claim);
        return reservedTasks.size() == claim.reservedTaskIds().size()
            && reservedTasks.stream().allMatch(task -> task.busy(now));
    }

    /**
     * Завершает только задачи текущего резервирования после проверки всего пакета.
     */
    public void complete(TaskClaim claim, Instant now) {
        projectAccess.lock(claim.projectId());
        List<Task> reservedTasks = owned(claim);
        if (reservedTasks.size() != claim.reservedTaskIds().size()
            || reservedTasks.stream().anyMatch(task -> !task.busy(now))) {
            throw new IllegalStateException("Резервирование задач устарело");
        }
        reservedTasks.forEach(task -> task.finish(now));
    }

    /**
     * Освобождает принадлежащие пакету устаревшие резервирования; истёкшие попытки учитываются как ошибки.
     */
    public void discard(TaskClaim claim) {
        projectAccess.lock(claim.projectId());
        Instant now = clock.instant();
        for (Task task : owned(claim)) {
            if (task.busy(now)) {
                task.discardClaim();
            } else {
                task.fail(now, taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval());
            }
        }
    }

    /**
     * Регистрирует ошибку только для ещё принадлежащих запуску задач.
     */
    public void failed(TaskClaim claim) {
        projectAccess.lock(claim.projectId());
        for (Task task : owned(claim)) {
            task.fail(clock.instant(), taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval());
        }
    }

    /**
     * Агрегирует состояния анализа задач проекта, количество просроченных и заблокированных задач.
     */
    @Transactional(readOnly = true)
    public TaskAnalysisSummary summary(Team team) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(team.timezone())));
        Map<String, Long> states = new HashMap<>();
        long overdue = 0, blocked = 0;
        Instant latest = null;
        for (StateTotals stateTotal : taskRepository.totals(team.projectId(), today)) {
            states.put(stateTotal.getState().name(), stateTotal.getAmount());
            overdue += stateTotal.getOverdue();
            blocked += stateTotal.getBlocked();
            if (stateTotal.getAnalyzed() != null && (latest == null || stateTotal.getAnalyzed().isAfter(latest))) {
                latest = stateTotal.getAnalyzed();
            }
        }
        return new TaskAnalysisSummary(latest, states, overdue, blocked);
    }

    /**
     * Проверяет существование задачи в пределах указанного проекта.
     */
    @Transactional(readOnly = true)
    public boolean exists(UUID projectId, UUID taskId) {
        return taskRepository.existsByProjectIdAndId(projectId, taskId);
    }

    /**
     * Загружает названия задач одним запросом и отмечает ссылки, доступные пользователю.
     */
    @Transactional(readOnly = true)
    public List<TaskLink> links(Team team, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return taskRepository.findAllById(ids).stream().filter(task -> team.projectId().equals(task.getProjectId()))
            .map(task -> new TaskLink(task.getId(), task.getCode(), task.getTitle(), taskPolicy.reads(team, task))).toList();
    }

}
