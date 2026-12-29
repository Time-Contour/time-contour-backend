package com.timecontour.tasks.internal.service;

import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.internal.entity.*;
import com.timecontour.tasks.internal.repository.*;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class TaskQueue implements TaskFacade {
    private final Tasks tasks;
    private final Comments notes;
    private final Relations edges;
    private final ProjectAccess access;
    private final TaskPolicy policy;
    private final Clock clock;

    @Transactional(readOnly=true)
    public List<UUID> candidates(UUID project) {
        return tasks.candidates(project,clock.instant(),PageRequest.of(0,200));
    }

    private record Group(List<Task> rows,Map<UUID,SortedSet<UUID>> neighbors) {}

    private Group group(UUID project,UUID anchor) {
        Set<UUID> visited=new LinkedHashSet<>(List.of(anchor));
        Set<UUID> frontier=Set.of(anchor);
        Map<UUID,SortedSet<UUID>> neighbors=new HashMap<>();
        for (int depth=0;depth<=3 && !frontier.isEmpty();depth++) {
            var next=new TreeSet<UUID>();
            for (var edge:edges.touching(frontier)) {
                var a=edge.getTaskId();
                var b=edge.getRelatedTaskId();
                neighbors.computeIfAbsent(a,k->new TreeSet<>()).add(b);
                neighbors.computeIfAbsent(b,k->new TreeSet<>()).add(a);
                if (!visited.contains(a)) next.add(a);
                if (!visited.contains(b)) next.add(b);
            }
            frontier=next.stream().limit(12-visited.size()).collect(Collectors.toSet());
            if (depth<3) visited.addAll(frontier);
        }
        var rows=tasks.findAllById(visited).stream().sorted(Comparator.comparing(Task::getId)).toList();
        if (rows.size()!=visited.size() || rows.stream().anyMatch(t->!project.equals(t.getProjectId()))) {
            throw new IllegalStateException("Некорректная связь задач");
        }
        neighbors.values().forEach(s -> s.retainAll(visited));
        return new Group(rows,neighbors);
    }

    private List<Snapshot> snapshot(Group group) {
        var ids=group.rows.stream().map(Task::getId).toList();
        var today=LocalDate.now(clock.withZone(ZoneId.of(access.timezone(group.rows.getFirst().getProjectId()))));
        var output=notes.output(ids,today.minusDays(14),today).stream().collect(Collectors.groupingBy(
                Comments.DailyTotal::getTask,Collectors.toMap(Comments.DailyTotal::getDayOfReport,Comments.DailyTotal::getTotal)));
        var history=notes.recent(ids).stream().collect(Collectors.groupingBy(TaskComment::getTaskId));
        return group.rows.stream().map(t -> new Snapshot(t.getId(),t.getCode(),t.getTitle(),t.getDescription(),
                t.getDepartmentId(),t.getAssigneeMemberId(),t.getStatus(),t.getPlannedStart(),t.getPlannedEnd(),
                t.getExpectedCompletionDate(),t.getActualEnd(),t.getBlockedReason(),t.getReviewComment(),t.getProgress(),
                t.getPlannedVolume(),t.getCompletedVolume(),t.getUnit(),Map.copyOf(output.getOrDefault(t.getId(),Map.of())),
                history.getOrDefault(t.getId(),List.of()).stream().map(c -> new Note(c.getCreatedAt(),
                        c.getText(),c.getReportDate(),c.getCompletedVolumeDelta(),c.getWorkerCount(),c.getDowntimeHours(),
                        c.getDowntimeReason())).toList(),List.copyOf(group.neighbors.getOrDefault(t.getId(),new TreeSet<>())),
                t.getUpdatedAt())).toList();
    }

    public Claim claim(UUID project,UUID anchor) {
        access.lock(project);
        var task=tasks.findByProjectIdAndId(project,anchor).orElse(null);
        var now=clock.instant();
        if (task==null || task.busy(now) || task.getAiNextAttemptAt()!=null && task.getAiNextAttemptAt().isAfter(now)) return null;
        var g=group(project,anchor);
        if (g.rows.stream().anyMatch(t->t.busy(now))) return null;
        var token=UUID.randomUUID();
        var claim=new Claim(project,anchor,token,snapshot(g));
        for (var row:g.rows) row.claim(token,now);
        return claim;
    }

    private List<Task> owned(Claim claim) {
        return tasks.findAllById(claim.group().stream().map(Snapshot::id).toList()).stream()
                .filter(t -> claim.token().equals(t.getAiClaimToken())).toList();
    }

    public boolean needsAnalysis(Claim claim,String hash) {
        var rows=owned(claim);
        if (rows.stream().anyMatch(row -> !hash.equals(row.getAiInputHash())
                || row.getAiAnalyzedAt()==null || !row.getAiAnalyzedAt().plus(Duration.ofHours(24)).isAfter(clock.instant()))) {
            return true;
        }
        rows.forEach(Task::unchanged);
        return false;
    }

    public boolean complete(Claim claim,String hash) {
        access.lock(claim.project());
        var rows=owned(claim);
        var now=clock.instant();
        if (rows.size()!=claim.group().size() || rows.stream().anyMatch(t -> !t.busy(now))
                || !claim.group().equals(snapshot(group(claim.project(),claim.anchor())))) {
            rows.forEach(t -> t.release("PENDING"));
            return false;
        }
        rows.forEach(t -> t.finish(now,hash));
        return true;
    }

    public void failed(Claim claim) {
        access.lock(claim.project());
        for (var row:owned(claim)) row.fail(clock.instant());
    }

    @Transactional(readOnly=true)
    public Summary summary(Team team) {
        var today = LocalDate.now(clock.withZone(ZoneId.of(team.timezone())));
        Map<String, Long> states = new HashMap<>();
        long overdue = 0, blocked = 0;
        Instant latest = null;
        for (var row : tasks.totals(team.projectId(), today)) {
            states.put(row.getState(), row.getAmount());
            overdue += row.getOverdue();
            blocked += row.getBlocked();
            if (row.getAnalyzed() != null && (latest == null || row.getAnalyzed().isAfter(latest))) {
                latest = row.getAnalyzed();
            }
        }
        return new Summary(latest, states, overdue, blocked);
    }

    @Transactional(readOnly = true)
    public boolean exists(UUID project, UUID task) {
        return tasks.existsByProjectIdAndId(project, task);
    }

    @Transactional(readOnly = true)
    public List<Link> links(Team team, Collection<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return tasks.findAllById(ids).stream().filter(task -> team.projectId().equals(task.getProjectId()))
                .map(task -> new Link(task.getId(), task.getCode(), task.getTitle(), policy.reads(team, task))).toList();
    }
}
