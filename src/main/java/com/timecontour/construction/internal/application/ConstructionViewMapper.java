package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.projects.domain.ProjectRole;
import com.timecontour.construction.internal.projects.dto.ProjectView;
import com.timecontour.construction.internal.projects.dto.WeeklyProgress;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import com.timecontour.construction.internal.works.domain.Forecast;
import com.timecontour.construction.internal.works.domain.WorkDependency;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;
import com.timecontour.construction.internal.works.domain.WorkStatus;
import com.timecontour.construction.internal.works.dto.ReportView;
import com.timecontour.construction.internal.works.dto.WorkDetailView;
import com.timecontour.construction.internal.works.dto.WorkView;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class ConstructionViewMapper {

    public List<WorkView> toWorkViews(ConstructionContext context) {
        Map<String, List<WorkItem>> worksByCrew = context.works().stream()
                .filter(work -> work.getCrewName() != null && !work.getCrewName().isBlank())
                .collect(Collectors.groupingBy(WorkItem::getCrewName));
        Set<UUID> conflictingWorkIds = new HashSet<>();

        for (List<WorkItem> crewWorks : worksByCrew.values()) {
            for (int firstIndex = 0; firstIndex < crewWorks.size(); firstIndex++) {
                WorkItem first = crewWorks.get(firstIndex);
                for (int secondIndex = firstIndex + 1; secondIndex < crewWorks.size(); secondIndex++) {
                    WorkItem second = crewWorks.get(secondIndex);
                    boolean bothActive = first.getStatus() != WorkStatus.ACCEPTED
                            && second.getStatus() != WorkStatus.ACCEPTED;
                    boolean datesOverlap = !first.getPlanStartDate().isAfter(second.getPlanEndDate())
                            && !second.getPlanStartDate().isAfter(first.getPlanEndDate());
                    if (bothActive && datesOverlap) {
                        conflictingWorkIds.add(first.getId());
                        conflictingWorkIds.add(second.getId());
                    }
                }
            }
        }

        return context.works().stream()
                .map(work -> toWorkView(work, context, conflictingWorkIds.contains(work.getId())))
                .toList();
    }

    public WorkView toWorkView(WorkItem work, ConstructionContext context) {
        return toWorkView(work, context, false);
    }

    public WorkDetailView toWorkDetailView(WorkItem work, ConstructionContext context) {
        UUID workId = work.getId();
        List<String> predecessors = context.dependencies().stream()
                .filter(dependency -> dependency.getSuccessor().getId().equals(workId))
                .map(dependency -> workLabel(dependency.getPredecessor()))
                .toList();
        List<String> successors = context.dependencies().stream()
                .filter(dependency -> dependency.getPredecessor().getId().equals(workId))
                .map(dependency -> workLabel(dependency.getSuccessor()))
                .toList();
        List<DepartmentTaskView> linkedTasks = context.tasks().stream()
                .filter(task -> task.getWorkItems().stream().anyMatch(linked -> linked.getId().equals(workId)))
                .map(this::toDepartmentTaskView)
                .toList();
        List<ReportView> reports = context.reports().stream()
                .filter(report -> report.getWorkItem().getId().equals(workId))
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed())
                .map(this::toReportView)
                .toList();

        return new WorkDetailView(toWorkView(work, context), reports, predecessors, successors, linkedTasks);
    }

    public DepartmentTaskView toDepartmentTaskView(DepartmentTask task) {
        return new DepartmentTaskView(
                task.getId(),
                task.getDepartment().getId(),
                task.getDepartment().getName(),
                task.getTitle(),
                task.getDescription(),
                task.getDueDate(),
                task.getExpectedReadyDate(),
                task.getStatus(),
                task.getAssigneeUserId(),
                task.getBlockerReason(),
                task.getWorkItems().stream().map(WorkItem::getCode).sorted().toList()
        );
    }

    public ReportView toReportView(WorkReport report) {
        return new ReportView(
                report.getId(),
                report.getWorkItem().getCode(),
                report.getWorkItem().getTitle(),
                report.getReportDate(),
                report.getCompletedVolume(),
                report.getWorkerCount(),
                report.getDowntimeHours(),
                report.getDowntimeReason(),
                report.getComment(),
                report.getAuthorUserId(),
                report.getCreatedAt()
        );
    }

    public ProjectView toProjectView(Project project, ProjectRole role, UUID departmentId) {
        return new ProjectView(
                project.getId(),
                project.getCode(),
                project.getName(),
                project.getLocation(),
                project.getPlanStartDate(),
                project.getPlanEndDate(),
                role,
                departmentId
        );
    }

    public List<WeeklyProgress> toWeeklyProgress(List<WorkReport> reports) {
        WeekFields weekFields = WeekFields.ISO;
        Map<String, BigDecimal> volumeByWeek = new TreeMap<>();
        for (WorkReport report : reports) {
            LocalDate date = report.getReportDate();
            String week = date.get(weekFields.weekBasedYear()) + "-W"
                    + String.format("%02d", date.get(weekFields.weekOfWeekBasedYear()));
            volumeByWeek.merge(week, report.getCompletedVolume(), BigDecimal::add);
        }
        return volumeByWeek.entrySet().stream()
                .map(entry -> new WeeklyProgress(entry.getKey(), entry.getValue()))
                .toList();
    }

    public Set<UUID> terminalWorkIds(List<WorkItem> works, List<WorkDependency> dependencies) {
        Set<UUID> workIdsWithSuccessors = dependencies.stream()
                .map(dependency -> dependency.getPredecessor().getId())
                .collect(Collectors.toSet());
        return works.stream()
                .map(WorkItem::getId)
                .filter(workId -> !workIdsWithSuccessors.contains(workId))
                .collect(Collectors.toSet());
    }

    private WorkView toWorkView(WorkItem work, ConstructionContext context, boolean crewConflict) {
        Forecast forecast = context.forecasts().get(work.getId());
        int progress = work.getPlannedVolume().signum() == 0
                ? 0
                : work.getCompletedVolume()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(work.getPlannedVolume(), 0, RoundingMode.HALF_UP)
                        .min(BigDecimal.valueOf(100))
                        .intValue();

        return new WorkView(
                work.getId(),
                work.getCode(),
                work.getTitle(),
                work.getLocation(),
                work.getUnit(),
                work.getPlannedVolume(),
                work.getCompletedVolume(),
                progress,
                work.getPlanStartDate(),
                work.getPlanEndDate(),
                forecast.forecastEndDate(),
                forecast.delayWorkingDays(),
                forecast.averageDailyOutput(),
                forecast.requiredDailyOutput(),
                work.getStatus(),
                forecast.riskLevel(),
                forecast.readiness(),
                work.getCrewName(),
                crewConflict,
                forecast.reasons()
        );
    }

    private static String workLabel(WorkItem work) {
        return work.getCode() + " — " + work.getTitle();
    }
}
