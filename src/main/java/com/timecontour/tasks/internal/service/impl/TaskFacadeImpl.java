package com.timecontour.tasks.internal.service.impl;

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
import java.time.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class TaskFacadeImpl implements TaskFacade {
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskRelationRepository taskRelationRepository;
    private final ProjectAccess projectAccess;
    private final TaskPolicy taskPolicy;
    private final Clock clock;
    private final TaskAnalysisProperties taskAnalysisProperties;

    /**
     * Возвращает подходящих кандидатов с учётом заданных фильтров.
     */
    @Transactional(readOnly = true)
    public List<UUID> candidates(UUID projectId) {
        return taskRepository.candidates(projectId, clock.instant(), PageRequest.of(0, taskAnalysisProperties.batchSize()));
    }

    private record Group(List<Task> tasks, Map<UUID, SortedSet<UUID>> neighbors) {
    }

    /**
     * Обходит ограниченное множество связанных задач для анализа.
     */
    private Group group(UUID projectId, UUID anchorTaskId) {
        Set<UUID> visited = new LinkedHashSet<>(List.of(anchorTaskId));
        Set<UUID> frontier = Set.of(anchorTaskId);
        Map<UUID, SortedSet<UUID>> neighbors = new HashMap<>();
        for (int depth = 0; depth <= taskAnalysisProperties.maxGroupDepth() && !frontier.isEmpty(); depth++) {
            TreeSet<UUID> next = new TreeSet<UUID>();
            for (TaskRelation edge : taskRelationRepository.touching(frontier)) {
                UUID taskId = edge.getTaskId();
                UUID relatedTaskId = edge.getRelatedTaskId();
                neighbors.computeIfAbsent(taskId, key -> new TreeSet<>()).add(relatedTaskId);
                neighbors.computeIfAbsent(relatedTaskId, key -> new TreeSet<>()).add(taskId);
                if (!visited.contains(taskId)) {
                    next.add(taskId);
                }
                if (!visited.contains(relatedTaskId)) {
                    next.add(relatedTaskId);
                }
            }
            frontier = next.stream().limit(taskAnalysisProperties.maxGroupSize() - visited.size()).collect(Collectors.toSet());
            if (depth < taskAnalysisProperties.maxGroupDepth()) {
                visited.addAll(frontier);
            }
        }
        List<Task> tasks = taskRepository.findAllById(visited).stream().sorted(Comparator.comparing(Task::getId)).toList();
        if (tasks.size() != visited.size() || tasks.stream().anyMatch(task -> !projectId.equals(task.getProjectId()))) {
            throw new IllegalStateException("Некорректная связь задач");
        }
        neighbors.values().forEach(s -> s.retainAll(visited));
        return new Group(tasks, neighbors);
    }

    /**
     * Формирует стабильный снимок данных, используя два пакетных запроса для всей группы задач.
     */
    private List<TaskSnapshot> snapshot(Group group) {
        return snapshot(group, taskAnalysisProperties.recentComments());
    }

    private List<TaskSnapshot> snapshot(Group group, int commentLimit) {
        List<UUID> taskIds = group.tasks().stream().map(Task::getId).toList();
        Map<UUID, List<TaskComment>> recentComments = taskCommentRepository.recent(taskIds, commentLimit)
            .stream()
            .collect(Collectors.groupingBy(TaskComment::getTaskId));

        List<TaskSnapshot> snapshots = new ArrayList<>();
        for (Task task : group.tasks()) {
            UUID taskId = task.getId();
            List<TaskComment> comments = recentComments.getOrDefault(taskId, List.of());
            SortedSet<UUID> neighbors = group.neighbors().getOrDefault(taskId, Collections.emptySortedSet());
            snapshots.add(TaskSnapshotMapper.toSnapshot(task, comments, neighbors));
        }
        return List.copyOf(snapshots);
    }

    /**
     * Резервирует анализ связанной группы задач на ограниченное время.
     */
    public TaskClaim claim(UUID projectId, UUID anchorTaskId) {
        projectAccess.lock(projectId);
        Task anchorTask = taskRepository.findByProjectIdAndId(projectId, anchorTaskId).orElse(null);
        Instant now = clock.instant();
        if (anchorTask == null || !eligible(anchorTask, now)) {
            return null;
        }
        Group taskGroup = group(projectId, anchorTaskId);
        List<Task> reservedTasks = taskGroup.tasks().stream()
            .filter(task -> eligible(task, now)).toList();
        if (reservedTasks.isEmpty()) {
            return null;
        }
        UUID claimToken = UUID.randomUUID();
        TaskClaim claim = new TaskClaim(projectId, anchorTaskId, claimToken, snapshot(taskGroup),
            reservedTasks.stream().map(Task::getId).toList());
        for (Task task : reservedTasks) {
            task.claim(claimToken, now, taskAnalysisProperties.leaseDuration());
        }
        return claim;
    }

    /**
     * Проверяет готовность задачи к анализу. Исчерпанная или просроченная
     * последняя попытка завершается без повторного обращения к AI.
     */
    private boolean eligible(Task task, Instant now) {
        if ("FAILED".equals(task.getAiStatus()) || task.busy(now)) {
            return false;
        }
        if (task.getAiAttempts() >= taskAnalysisProperties.maxAttempts()) {
            task.fail(now, taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval());
            return false;
        }
        return switch (task.getAiStatus()) {
            case "PENDING", "PROCESSING" -> true;
            case "RETRY" -> task.getAiNextAttemptAt() != null && !task.getAiNextAttemptAt().isAfter(now);
            case "ANALYZED" -> !Set.of("ACCEPTED", "COMPLETED").contains(task.getStatus())
                && task.getAiNextAttemptAt() != null && !task.getAiNextAttemptAt().isAfter(now);
            default -> false;
        };
    }

    /**
     * Загружает только задачи с указанным действующим резервированием анализа.
     */
    private List<Task> owned(TaskClaim claim) {
        return taskRepository.findAllById(claim.reservedTaskIds()).stream()
            .filter(task -> claim.claimToken().equals(task.getAiClaimToken())).toList();
    }

    /**
     * Завершает зарезервированный анализ, если резервирование и снимок задач остаются действительными.
     */
    public boolean complete(TaskClaim claim, String hash) {
        projectAccess.lock(claim.projectId());
        List<Task> reservedTasks = owned(claim);
        Instant now = clock.instant();
        if (reservedTasks.stream().anyMatch(task -> !task.busy(now))) {
            for (Task task : reservedTasks) {
                task.fail(now, taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval());
            }
            return false;
        }
        if (reservedTasks.size() != claim.reservedTaskIds().size()
            || !claim.snapshots().equals(snapshot(group(claim.projectId(), claim.anchorTaskId())))) {
            reservedTasks.forEach(Task::discardClaim);
            return false;
        }
        reservedTasks.forEach(task -> task.finish(now, taskAnalysisProperties.refreshInterval()));
        return true;
    }

    /**
     * Освобождает резервирование после ошибки анализа и сохраняет состояние повторной попытки.
     */
    public void discard(TaskClaim claim) {
        projectAccess.lock(claim.projectId());
        owned(claim).forEach(task -> task.discardClaim());
    }

    /** Регистрирует ошибку только для ещё принадлежащих запуску задач. */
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
            states.put(stateTotal.getState(), stateTotal.getAmount());
            overdue += stateTotal.getOverdue();
            blocked += stateTotal.getBlocked();
            if (stateTotal.getAnalyzed() != null && (latest == null || stateTotal.getAnalyzed().isAfter(latest))) {
                latest = stateTotal.getAnalyzed();
            }
        }
        return new TaskAnalysisSummary(latest, states, overdue, blocked);
    }

    /**
     * Проверяет наличие ресурса в заданной области.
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

    /** Загружает все задачи отчёта и последние комментарии одним пакетным запросом. */
    @Transactional(readOnly = true)
    public List<TaskSnapshot> snapshots(UUID projectId, Collection<UUID> taskIds, int commentLimit) {
        if (taskIds.isEmpty()) {
            return List.of();
        }
        List<Task> tasks = taskRepository.findAllById(taskIds).stream()
            .sorted(Comparator.comparing(Task::getId)).toList();
        if (tasks.size() != taskIds.size() || tasks.stream().anyMatch(task -> !projectId.equals(task.getProjectId()))) {
            throw new IllegalStateException("Отчёт содержит задачи другого проекта.");
        }
        Map<UUID, SortedSet<UUID>> neighbors = new HashMap<>();
        Set<UUID> selectedIds = new HashSet<>(taskIds);
        for (TaskRelation relation : taskRelationRepository.touching(taskIds)) {
            if (selectedIds.contains(relation.getTaskId()) && selectedIds.contains(relation.getRelatedTaskId())) {
                neighbors.computeIfAbsent(relation.getTaskId(), key -> new TreeSet<>()).add(relation.getRelatedTaskId());
                neighbors.computeIfAbsent(relation.getRelatedTaskId(), key -> new TreeSet<>()).add(relation.getTaskId());
            }
        }
        return snapshot(new Group(tasks, neighbors), commentLimit);
    }
}
