package com.timecontour.construction.internal.projects.application;

import com.timecontour.construction.internal.application.ConstructionContext;
import com.timecontour.construction.internal.application.ConstructionContextLoader;
import com.timecontour.construction.internal.application.ConstructionViewMapper;
import com.timecontour.construction.internal.projects.application.port.in.ProjectQueries;
import com.timecontour.construction.internal.projects.application.port.out.DepartmentStore;
import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.dto.DepartmentView;
import com.timecontour.construction.internal.projects.dto.OverviewView;
import com.timecontour.construction.internal.projects.dto.ProjectView;
import com.timecontour.construction.internal.projects.dto.ReportsView;
import com.timecontour.construction.internal.risks.domain.RiskLevel;
import com.timecontour.construction.internal.risks.domain.service.RiskCalculator;
import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import com.timecontour.construction.internal.works.domain.WorkReport;
import com.timecontour.construction.internal.works.domain.WorkStatus;
import com.timecontour.construction.internal.works.dto.ReportView;
import com.timecontour.construction.internal.works.dto.WorkView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProjectQueryService implements ProjectQueries {

    private final ProjectMemberStore projectMemberRepository;
    private final DepartmentStore departmentRepository;
    private final ConstructionContextLoader contextLoader;
    private final ConstructionViewMapper viewMapper;

    public ProjectQueryService(
            ProjectMemberStore projectMemberRepository,
            DepartmentStore departmentRepository,
            ConstructionContextLoader contextLoader,
            ConstructionViewMapper viewMapper
    ) {
        this.projectMemberRepository = projectMemberRepository;
        this.departmentRepository = departmentRepository;
        this.contextLoader = contextLoader;
        this.viewMapper = viewMapper;
    }

    @Override
    public List<ProjectView> listProjects(UUID userId) {
        return projectMemberRepository.findByUserIdOrderByProject_NameAsc(userId).stream()
                .map(this::toProjectView)
                .toList();
    }

    @Override
    public OverviewView getOverview(UUID projectId) {
        ConstructionContext context = contextLoader.load(projectId);
        List<WorkView> workViews = viewMapper.toWorkViews(context);
        List<DepartmentTaskView> taskViews = context.tasks().stream()
                .map(viewMapper::toDepartmentTaskView)
                .toList();

        List<WorkView> criticalWorks = workViews.stream()
                .filter(work -> work.riskLevel() != RiskLevel.LOW)
                .sorted(Comparator.comparingLong(WorkView::delayWorkingDays).reversed())
                .limit(5)
                .toList();
        List<DepartmentTaskView> urgentTasks = taskViews.stream()
                .filter(task -> task.status() == DepartmentTaskStatus.BLOCKED
                        || task.status() == DepartmentTaskStatus.IN_PROGRESS)
                .sorted(Comparator.comparing(DepartmentTaskView::dueDate))
                .limit(5)
                .toList();

        var terminalWorkIds = viewMapper.terminalWorkIds(context.works(), context.dependencies());
        LocalDate forecastEndDate = context.works().stream()
                .filter(work -> terminalWorkIds.contains(work.getId()))
                .map(work -> context.forecasts().get(work.getId()).forecastEndDate())
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(context.project().getPlanEndDate());
        long projectedDelay = forecastEndDate.isAfter(context.project().getPlanEndDate())
                ? RiskCalculator.countWorkingDays(context.project().getPlanEndDate().plusDays(1), forecastEndDate)
                : 0;

        return new OverviewView(
                viewMapper.toProjectView(context.project(), null, null),
                context.works().size(),
                context.works().stream().filter(work -> work.getStatus() != WorkStatus.ACCEPTED).count(),
                workViews.stream().filter(work -> work.riskLevel() != RiskLevel.LOW).count(),
                context.tasks().stream().filter(task -> task.getStatus() == DepartmentTaskStatus.BLOCKED).count(),
                forecastEndDate,
                projectedDelay,
                criticalWorks,
                urgentTasks,
                viewMapper.toWeeklyProgress(context.reports())
        );
    }

    @Override
    public List<DepartmentView> listDepartments(UUID projectId) {
        contextLoader.requireProject(projectId);
        return departmentRepository.findByProjectIdOrderByNameAsc(projectId).stream()
                .map(department -> new DepartmentView(department.getId(), department.getCode(), department.getName()))
                .toList();
    }

    @Override
    public ReportsView getReports(UUID projectId) {
        ConstructionContext context = contextLoader.load(projectId);
        BigDecimal completedVolume = context.reports().stream()
                .map(WorkReport::getCompletedVolume)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal downtimeHours = context.reports().stream()
                .map(WorkReport::getDowntimeHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long reportedWorkCount = context.reports().stream()
                .map(report -> report.getWorkItem().getId())
                .distinct()
                .count();
        List<ReportView> latestReports = context.reports().stream()
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed())
                .limit(12)
                .map(viewMapper::toReportView)
                .toList();

        return new ReportsView(
                context.reports().size(),
                completedVolume,
                downtimeHours,
                reportedWorkCount,
                latestReports,
                viewMapper.toWeeklyProgress(context.reports())
        );
    }

    private ProjectView toProjectView(ProjectMember member) {
        return viewMapper.toProjectView(
                member.getProject(),
                member.getRole(),
                member.getDepartment() == null ? null : member.getDepartment().getId()
        );
    }
}
