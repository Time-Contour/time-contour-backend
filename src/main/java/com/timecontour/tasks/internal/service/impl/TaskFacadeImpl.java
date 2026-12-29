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
import java.math.BigDecimal;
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
    public List<UUID> candidates(UUID project) {
        return taskRepository.candidates(project, clock.instant(), PageRequest.of(0, taskAnalysisProperties.batchSize()));
    }

    private record Group(List<Task> rows, Map<UUID, SortedSet<UUID>> neighbors) {
    }

    /**
     * Обходит ограниченное множество связанных задач для анализа.
     */
    private Group group(UUID project, UUID anchor) {
        Set<UUID> visited = new LinkedHashSet<>(List.of(anchor));
        Set<UUID> frontier = Set.of(anchor);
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
        List<Task> rows = taskRepository.findAllById(visited).stream().sorted(Comparator.comparing(Task::getId)).toList();
        if (rows.size() != visited.size() || rows.stream().anyMatch(t -> !project.equals(t.getProjectId()))) {
            throw new IllegalStateException("Некорректная связь задач");
        }
        neighbors.values().forEach(s -> s.retainAll(visited));
        return new Group(rows, neighbors);
    }

    /**
     * Формирует стабильный снимок данных, используя два пакетных запроса для всей группы задач.
     */
    private List<TaskSnapshot> snapshot(Group group) {
        List<UUID> taskIds = group.rows().stream().map(Task::getId).toList();
        UUID projectId = group.rows().getFirst().getProjectId();
        ZoneId projectZone = ZoneId.of(projectAccess.timezone(projectId));
        LocalDate today = LocalDate.now(clock.withZone(projectZone));

        Map<UUID, Map<LocalDate, BigDecimal>> dailyOutput = loadDailyOutput(taskIds, today);
        Map<UUID, List<TaskComment>> recentComments = taskCommentRepository.recent(taskIds, taskAnalysisProperties.recentComments())
            .stream()
            .collect(Collectors.groupingBy(TaskComment::getTaskId));

        List<TaskSnapshot> snapshots = new ArrayList<>();
        for (Task task : group.rows()) {
            UUID taskId = task.getId();
            Map<LocalDate, BigDecimal> output = dailyOutput.getOrDefault(taskId, Map.of());
            List<TaskComment> comments = recentComments.getOrDefault(taskId, List.of());
            SortedSet<UUID> neighbors = group.neighbors().getOrDefault(taskId, Collections.emptySortedSet());
            snapshots.add(TaskSnapshotMapper.toSnapshot(task, output, comments, neighbors));
        }
        return List.copyOf(snapshots);
    }

    /**
     * Группирует объёмы выполненных работ по задачам и датам смен за настроенный период.
     */
    private Map<UUID, Map<LocalDate, BigDecimal>> loadDailyOutput(List<UUID> taskIds, LocalDate today) {
        List<TaskCommentRepository.DailyTotal> dailyTotals =
            taskCommentRepository.output(taskIds, today.minusDays(taskAnalysisProperties.historyDays()), today);
        return dailyTotals.stream().collect(Collectors.groupingBy(
            TaskCommentRepository.DailyTotal::getTask,
            Collectors.toMap(TaskCommentRepository.DailyTotal::getDayOfReport,
                TaskCommentRepository.DailyTotal::getTotal)));
    }

    /**
     * Резервирует анализ связанной группы задач на ограниченное время.
     */
    public TaskClaim claim(UUID project, UUID anchor) {
        projectAccess.lock(project);
        Task task = taskRepository.findByProjectIdAndId(project, anchor).orElse(null);
        Instant now = clock.instant();
        if (task == null || task.busy(now) || task.getAiNextAttemptAt() != null && task.getAiNextAttemptAt().isAfter(now)) {
            return null;
        }
        Group taskGroup = group(project, anchor);
        if (taskGroup.rows().stream().anyMatch(t -> t.busy(now))) {
            return null;
        }
        UUID token = UUID.randomUUID();
        TaskClaim claim = new TaskClaim(project, anchor, token, snapshot(taskGroup));
        for (Task row : taskGroup.rows()) {
            row.claim(token, now, taskAnalysisProperties.leaseDuration());
        }
        return claim;
    }

    /**
     * Загружает только задачи с указанным действующим резервированием анализа.
     */
    private List<Task> owned(TaskClaim claim) {
        return taskRepository.findAllById(claim.group().stream().map(TaskSnapshot::id).toList()).stream()
            .filter(t -> claim.token().equals(t.getAiClaimToken())).toList();
    }

    /**
     * Проверяет, изменились ли входные данные или истёк срок действия предыдущего анализа.
     */
    public boolean needsAnalysis(TaskClaim claim, String hash) {
        List<Task> rows = owned(claim);
        if (rows.stream().anyMatch(row -> !hash.equals(row.getAiInputHash())
            || row.getAiAnalyzedAt() == null || !row.getAiAnalyzedAt().plus(taskAnalysisProperties.refreshInterval()).isAfter(clock.instant()))) {
            return true;
        }
        rows.forEach(row -> row.unchanged(taskAnalysisProperties.refreshInterval()));
        return false;
    }

    /**
     * Завершает зарезервированный анализ, если резервирование и снимок задач остаются действительными.
     */
    public boolean complete(TaskClaim claim, String hash) {
        projectAccess.lock(claim.project());
        List<Task> rows = owned(claim);
        Instant now = clock.instant();
        if (rows.size() != claim.group().size() || rows.stream().anyMatch(t -> !t.busy(now))
            || !claim.group().equals(snapshot(group(claim.project(), claim.anchor())))) {
            rows.forEach(t -> t.release("PENDING"));
            return false;
        }
        rows.forEach(t -> t.finish(now, hash, taskAnalysisProperties.refreshInterval()));
        return true;
    }

    /**
     * Освобождает резервирование после ошибки анализа и сохраняет состояние повторной попытки.
     */
    public void failed(TaskClaim claim) {
        projectAccess.lock(claim.project());
        for (Task row : owned(claim)) {
            row.fail(clock.instant(), taskAnalysisProperties.maxAttempts(), taskAnalysisProperties.retryInterval(), taskAnalysisProperties.refreshInterval());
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
        for (StateTotals row : taskRepository.totals(team.projectId(), today)) {
            states.put(row.getState(), row.getAmount());
            overdue += row.getOverdue();
            blocked += row.getBlocked();
            if (row.getAnalyzed() != null && (latest == null || row.getAnalyzed().isAfter(latest))) {
                latest = row.getAnalyzed();
            }
        }
        return new TaskAnalysisSummary(latest, states, overdue, blocked);
    }

    /**
     * Проверяет наличие ресурса в заданной области.
     */
    @Transactional(readOnly = true)
    public boolean exists(UUID project, UUID task) {
        return taskRepository.existsByProjectIdAndId(project, task);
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
