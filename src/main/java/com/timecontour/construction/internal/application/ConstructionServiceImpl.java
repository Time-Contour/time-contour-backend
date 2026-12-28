package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.application.RiskCalculator.Forecast;
import com.timecontour.construction.internal.domain.*;
import com.timecontour.construction.internal.dto.*;
import com.timecontour.construction.internal.persistence.*;
import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;
import com.timecontour.construction.internal.risk.RiskRecommendation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConstructionServiceImpl implements ConstructionService {
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final DepartmentRepository departmentRepository;
    private final WorkItemRepository workItemRepository;
    private final WorkReportRepository workReportRepository;
    private final WorkDependencyRepository workDependencyRepository;
    private final DepartmentTaskRepository departmentTaskRepository;
    private final RiskDecisionRepository riskDecisionRepository;
    private final AuditLogRepository auditLogRepository;
    private final RiskCalculator riskCalculator;
    private final RiskInsightService riskInsightService;
    private final Clock clock;

    @Override
    public List<ProjectView> listProjects(UUID userId) {
        return projectMemberRepository.findByUserIdOrderByProject_NameAsc(userId).stream()
                .map(member -> toProjectView(member.getProject(), member.getRole(),
                        member.getDepartment() == null ? null : member.getDepartment().getId()))
                .toList();
    }

    @Override
    public OverviewView getOverview(UUID projectId) {
        Project project = getProject(projectId);
        Context context = loadContext(projectId);
        List<WorkView> views = toWorkViews(context);
        List<DepartmentTaskView> taskViews = context.tasks().stream().map(this::toTaskView).toList();
        List<WorkView> criticalWorks = views.stream()
                .filter(work -> work.riskLevel() != RiskLevel.LOW)
                .sorted(Comparator.comparingLong(WorkView::delayWorkingDays).reversed())
                .limit(5).toList();
        List<DepartmentTaskView> urgentTasks = taskViews.stream()
                .filter(task -> task.status() == DepartmentTaskStatus.BLOCKED
                        || task.status() == DepartmentTaskStatus.IN_PROGRESS)
                .sorted(Comparator.comparing(DepartmentTaskView::dueDate))
                .limit(5).toList();

        Set<UUID> terminalIds = terminalWorkIds(context.works(), context.dependencies());
        LocalDate forecastEnd = context.works().stream()
                .filter(work -> terminalIds.contains(work.getId()))
                .map(work -> context.forecasts().get(work.getId()).forecastEndDate())
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(project.getPlanEndDate());
        long projectDelay = forecastEnd.isAfter(project.getPlanEndDate())
                ? RiskCalculator.countWorkingDays(project.getPlanEndDate().plusDays(1), forecastEnd) : 0;

        return new OverviewView(
                toProjectView(project, null, null),
                context.works().size(),
                context.works().stream().filter(work -> work.getStatus() != WorkStatus.ACCEPTED).count(),
                views.stream().filter(work -> work.riskLevel() != RiskLevel.LOW).count(),
                context.tasks().stream().filter(task -> task.getStatus() == DepartmentTaskStatus.BLOCKED).count(),
                forecastEnd,
                projectDelay,
                criticalWorks,
                urgentTasks,
                weeklyProgress(context.reports())
        );
    }

    @Override
    public List<DepartmentView> listDepartments(UUID projectId) {
        getProject(projectId);
        return departmentRepository.findByProjectIdOrderByNameAsc(projectId).stream()
                .map(department -> new DepartmentView(department.getId(), department.getCode(), department.getName()))
                .toList();
    }

    @Override
    public List<WorkView> listWorks(UUID projectId) {
        return toWorkViews(loadContext(projectId));
    }

    @Override
    public WorkDetailView getWork(UUID projectId, UUID workId) {
        Context context = loadContext(projectId);
        WorkItem work = context.works().stream().filter(item -> item.getId().equals(workId))
                .findFirst().orElseThrow(() -> notFound("Работа не найдена."));
        List<String> predecessors = context.dependencies().stream()
                .filter(dependency -> dependency.getSuccessor().getId().equals(workId))
                .map(dependency -> dependency.getPredecessor().getCode() + " — " + dependency.getPredecessor().getTitle())
                .toList();
        List<String> successors = context.dependencies().stream()
                .filter(dependency -> dependency.getPredecessor().getId().equals(workId))
                .map(dependency -> dependency.getSuccessor().getCode() + " — " + dependency.getSuccessor().getTitle())
                .toList();
        List<DepartmentTaskView> linkedTasks = context.tasks().stream()
                .filter(task -> task.getWorkItems().stream().anyMatch(linked -> linked.getId().equals(workId)))
                .map(this::toTaskView).toList();
        List<ReportView> reports = context.reports().stream()
                .filter(report -> report.getWorkItem().getId().equals(workId))
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed())
                .map(ConstructionServiceImpl::toReportView).toList();
        return new WorkDetailView(toWorkView(work, context, false), reports, predecessors, successors, linkedTasks);
    }

    @Override
    @Transactional
    public WorkView createWork(UUID projectId, UUID actorId, WorkCreateRequest request) {
        Project project = getProject(projectId);
        validateDates(request.planStartDate(), request.planEndDate());
        if (workItemRepository.findByProjectIdAndCode(projectId, request.code().strip()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Код работы уже используется в проекте.");
        }
        ensureProjectMember(projectId, request.responsibleUserId());
        ensureProjectMember(projectId, request.brigadierUserId());

        WorkItem work = WorkItem.builder()
                .project(project).code(request.code().strip()).title(request.title().strip())
                .description(trimToNull(request.description())).location(trimToNull(request.location()))
                .unit(request.unit().strip()).plannedVolume(request.plannedVolume())
                .completedVolume(BigDecimal.ZERO).planStartDate(request.planStartDate())
                .planEndDate(request.planEndDate()).status(WorkStatus.PLANNED)
                .responsibleUserId(request.responsibleUserId()).brigadierUserId(request.brigadierUserId())
                .crewName(trimToNull(request.crewName())).build();
        workItemRepository.save(work);
        audit(project, actorId, "WORK", work.getId(), "CREATED", work.getCode());
        return listWorks(projectId).stream().filter(item -> item.id().equals(work.getId())).findFirst().orElseThrow();
    }

    @Override
    @Transactional
    public ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request) {
        WorkItem work = getWorkEntity(projectId, workId);
        assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());
        BigDecimal newTotal = work.getCompletedVolume().add(request.completedVolume());
        if (newTotal.compareTo(work.getPlannedVolume()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Объём отчёта превышает оставшийся объём работы.");
        }
        WorkReport report = WorkReport.builder()
                .workItem(work).authorUserId(actorId).reportDate(request.reportDate())
                .completedVolume(request.completedVolume()).workerCount(request.workerCount())
                .downtimeHours(request.downtimeHours()).downtimeReason(trimToNull(request.downtimeReason()))
                .comment(trimToNull(request.comment())).build();
        work.setCompletedVolume(newTotal);
        work.setStatus(WorkStatus.IN_PROGRESS);
        workItemRepository.save(work);
        workReportRepository.save(report);
        audit(work.getProject(), actorId, "WORK_REPORT", report.getId(), "CREATED",
                "Сменный отчёт по работе " + work.getCode());
        return toReportView(report);
    }

    @Override
    @Transactional
    public void submitForReview(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = getWorkEntity(projectId, workId);
        assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());
        if (work.getCompletedVolume().compareTo(work.getPlannedVolume()) < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Нельзя передать на приёмку незавершённый объём.");
        }
        if (work.getStatus() == WorkStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Работа уже принята.");
        }
        work.setStatus(WorkStatus.ON_REVIEW);
        workItemRepository.save(work);
        audit(work.getProject(), actorId, "WORK", workId, "SUBMITTED_FOR_REVIEW", work.getCode());
    }

    @Override
    @Transactional
    public void acceptWork(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = getWorkEntity(projectId, workId);
        if (work.getStatus() != WorkStatus.ON_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Работа не находится на приёмке.");
        }
        work.setStatus(WorkStatus.ACCEPTED);
        work.setReviewComment(null);
        workItemRepository.save(work);
        audit(work.getProject(), actorId, "WORK", workId, "ACCEPTED", work.getCode());
    }

    @Override
    @Transactional
    public void returnWork(UUID projectId, UUID workId, UUID actorId, String comment) {
        WorkItem work = getWorkEntity(projectId, workId);
        if (work.getStatus() != WorkStatus.ON_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Работа не находится на приёмке.");
        }
        work.setStatus(WorkStatus.IN_PROGRESS);
        work.setReviewComment(trimToNull(comment));
        workItemRepository.save(work);
        audit(work.getProject(), actorId, "WORK", workId, "RETURNED_FOR_REVISION", comment);
    }

    @Override
    public List<DepartmentTaskView> listDepartmentTasks(UUID projectId) {
        getProject(projectId);
        return departmentTaskRepository.findByProjectIdOrderByDueDateAsc(projectId).stream()
                .map(this::toTaskView).toList();
    }

    @Override
    @Transactional
    public DepartmentTaskView createDepartmentTask(UUID projectId, UUID actorId, DepartmentTaskCreateRequest request) {
        Project project = getProject(projectId);
        Department department = departmentRepository.findByIdAndProjectId(request.departmentId(), projectId)
                .orElseThrow(() -> notFound("Отдел не найден."));
        List<WorkItem> linkedWorks = workItemRepository.findAllById(request.workIds());
        long distinctIds = request.workIds().stream().distinct().count();
        if (linkedWorks.size() != distinctIds
                || linkedWorks.stream().anyMatch(work -> !work.getProject().getId().equals(projectId))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "В списке есть работы из другого проекта.");
        }
        ensureProjectMember(projectId, request.assigneeUserId());
        assertDepartmentHeadOwns(projectId, actorId, department);
        DepartmentTask task = DepartmentTask.builder()
                .project(project).department(department).title(request.title().strip())
                .description(trimToNull(request.description())).dueDate(request.dueDate())
                .expectedReadyDate(request.expectedReadyDate()).status(DepartmentTaskStatus.OPEN)
                .assigneeUserId(request.assigneeUserId()).workItems(new HashSet<>(linkedWorks)).build();
        departmentTaskRepository.save(task);
        audit(project, actorId, "DEPARTMENT_TASK", task.getId(), "CREATED", task.getTitle());
        return toTaskView(task);
    }

    @Override
    @Transactional
    public DepartmentTaskView updateDepartmentTask(UUID projectId, UUID taskId, UUID actorId,
                                                   DepartmentTaskUpdateRequest request) {
        DepartmentTask task = departmentTaskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> notFound("Задача отдела не найдена."));
        assertTaskAssigneeOrSupervisor(projectId, actorId, task);
        if (request.status() == DepartmentTaskStatus.BLOCKED
                && (request.blockerReason() == null || request.blockerReason().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите причину блокировки.");
        }
        task.setStatus(request.status());
        task.setExpectedReadyDate(request.expectedReadyDate());
        task.setBlockerReason(trimToNull(request.blockerReason()));
        departmentTaskRepository.save(task);
        audit(task.getProject(), actorId, "DEPARTMENT_TASK", taskId, "STATUS_CHANGED", request.status().name());
        return toTaskView(task);
    }

    @Override
    public List<WorkView> listRisks(UUID projectId) {
        return toWorkViews(loadContext(projectId)).stream()
                .filter(work -> work.riskLevel() != RiskLevel.LOW)
                .sorted(Comparator.comparingLong(WorkView::delayWorkingDays).reversed()).toList();
    }

    @Override
    public RiskAnalysisView analyzeRisk(UUID projectId, UUID workId) {
        Context context = loadContext(projectId);
        WorkItem work = context.works().stream().filter(item -> item.getId().equals(workId))
                .findFirst().orElseThrow(() -> notFound("Работа не найдена."));
        WorkView view = toWorkView(work, context, false);
        List<String> dependentWorks = context.dependencies().stream()
                .filter(dependency -> dependency.getPredecessor().getId().equals(workId))
                .map(dependency -> dependency.getSuccessor().getCode() + " — " + dependency.getSuccessor().getTitle())
                .toList();
        List<String> recentReasons = context.reports().stream()
                .filter(report -> report.getWorkItem().getId().equals(workId))
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed()).limit(5)
                .map(report -> report.getDowntimeReason() == null ? report.getComment() : report.getDowntimeReason())
                .filter(reason -> reason != null && !reason.isBlank()).toList();
        RiskContext riskContext = new RiskContext(work.getCode(), work.getTitle(), view.riskLevel().name(),
                work.getPlanEndDate(), view.forecastEndDate(), view.delayWorkingDays(),
                work.getPlannedVolume().subtract(work.getCompletedVolume()).max(BigDecimal.ZERO),
                work.getUnit(), view.averageDailyOutput(), view.requiredDailyOutput(),
                view.riskReasons(), recentReasons, dependentWorks);
        RiskInsight insight = riskInsightService.explain(riskContext);
        List<RecommendedAction> recommendations = insight.recommendedActions().stream()
                .map(action -> new RecommendedAction(
                        action.title(),
                        action.reason(),
                        action.responsibleRole(),
                        action.dueInDays()
                ))
                .toList();
        return new RiskAnalysisView(view, insight.summary(), insight.causes(),
                recommendations, insight.source(), insight.analyzedAt());
    }

    @Override
    @Transactional
    public RiskDecisionView createRiskDecision(UUID projectId, UUID workId, UUID actorId,
                                               RiskDecisionRequest request) {
        Project project = getProject(projectId);
        WorkItem work = getWorkEntity(projectId, workId);
        ensureProjectMember(projectId, request.responsibleUserId());
        RiskDecision decision = RiskDecision.builder().project(project).workItem(work)
                .authorUserId(actorId).decision(request.decision().strip()).action(request.action().strip())
                .responsibleUserId(request.responsibleUserId()).followUpDate(request.followUpDate()).build();
        riskDecisionRepository.save(decision);
        audit(project, actorId, "RISK_DECISION", decision.getId(), "CREATED", decision.getAction());
        return new RiskDecisionView(decision.getId(), work.getCode(), decision.getDecision(),
                decision.getAction(), decision.getResponsibleUserId(), decision.getFollowUpDate(),
                actorId, decision.getCreatedAt());
    }

    @Override
    public ReportsView getReports(UUID projectId) {
        Context context = loadContext(projectId);
        BigDecimal completed = context.reports().stream().map(WorkReport::getCompletedVolume)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal downtime = context.reports().stream().map(WorkReport::getDowntimeHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long reportedWorks = context.reports().stream().map(report -> report.getWorkItem().getId()).distinct().count();
        List<ReportView> latest = context.reports().stream()
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed()).limit(12)
                .map(ConstructionServiceImpl::toReportView).toList();
        return new ReportsView(context.reports().size(), completed, downtime, reportedWorks,
                latest, weeklyProgress(context.reports()));
    }

    private Context loadContext(UUID projectId) {
        getProject(projectId);
        List<WorkItem> works = workItemRepository.findByProjectIdOrderByPlanStartDateAsc(projectId);
        List<UUID> workIds = works.stream().map(WorkItem::getId).toList();
        List<WorkReport> reports = workIds.isEmpty() ? List.of()
                : workReportRepository.findByWorkItemIdInOrderByReportDateAsc(workIds);
        List<DepartmentTask> tasks = departmentTaskRepository.findByProjectIdOrderByDueDateAsc(projectId);
        List<WorkDependency> dependencies = workDependencyRepository.findByProjectId(projectId);
        Map<UUID, Forecast> forecasts = riskCalculator.calculate(works, reports, tasks, dependencies);
        return new Context(works, reports, tasks, dependencies, forecasts);
    }

    private List<WorkView> toWorkViews(Context context) {
        Map<String, List<WorkItem>> crews = context.works().stream()
                .filter(work -> work.getCrewName() != null && !work.getCrewName().isBlank())
                .collect(Collectors.groupingBy(WorkItem::getCrewName));
        Set<UUID> conflicts = new HashSet<>();
        for (List<WorkItem> crewWorks : crews.values()) {
            for (int i = 0; i < crewWorks.size(); i++) {
                WorkItem first = crewWorks.get(i);
                for (int j = i + 1; j < crewWorks.size(); j++) {
                    WorkItem second = crewWorks.get(j);
                    boolean active = first.getStatus() != WorkStatus.ACCEPTED && second.getStatus() != WorkStatus.ACCEPTED;
                    boolean overlaps = !first.getPlanStartDate().isAfter(second.getPlanEndDate())
                            && !second.getPlanStartDate().isAfter(first.getPlanEndDate());
                    if (active && overlaps) {
                        conflicts.add(first.getId());
                        conflicts.add(second.getId());
                    }
                }
            }
        }
        return context.works().stream()
                .map(work -> toWorkView(work, context, conflicts.contains(work.getId()))).toList();
    }

    private WorkView toWorkView(WorkItem work, Context context, boolean crewConflict) {
        Forecast forecast = context.forecasts().get(work.getId());
        int progress = work.getPlannedVolume().signum() == 0 ? 0
                : work.getCompletedVolume().multiply(BigDecimal.valueOf(100))
                .divide(work.getPlannedVolume(), 0, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(100)).intValue();
        return new WorkView(work.getId(), work.getCode(), work.getTitle(), work.getLocation(), work.getUnit(),
                work.getPlannedVolume(), work.getCompletedVolume(), progress, work.getPlanStartDate(),
                work.getPlanEndDate(), forecast.forecastEndDate(), forecast.delayWorkingDays(),
                forecast.averageDailyOutput(), forecast.requiredDailyOutput(), work.getStatus(),
                forecast.riskLevel(), forecast.readiness(), work.getCrewName(), crewConflict, forecast.reasons());
    }

    private WorkView toWorkView(WorkItem work, Context context) {
        return toWorkView(work, context, false);
    }

    private DepartmentTaskView toTaskView(DepartmentTask task) {
        return new DepartmentTaskView(task.getId(), task.getDepartment().getId(), task.getDepartment().getName(),
                task.getTitle(), task.getDescription(), task.getDueDate(), task.getExpectedReadyDate(),
                task.getStatus(), task.getAssigneeUserId(), task.getBlockerReason(),
                task.getWorkItems().stream().map(WorkItem::getCode).sorted().toList());
    }

    private static ReportView toReportView(WorkReport report) {
        return new ReportView(report.getId(), report.getWorkItem().getCode(), report.getWorkItem().getTitle(),
                report.getReportDate(), report.getCompletedVolume(), report.getWorkerCount(),
                report.getDowntimeHours(), report.getDowntimeReason(), report.getComment(),
                report.getAuthorUserId(), report.getCreatedAt());
    }

    private static ProjectView toProjectView(Project project, ProjectRole role, UUID departmentId) {
        return new ProjectView(project.getId(), project.getCode(), project.getName(), project.getLocation(),
                project.getPlanStartDate(), project.getPlanEndDate(), role, departmentId);
    }

    private static List<WeeklyProgress> weeklyProgress(List<WorkReport> reports) {
        WeekFields weekFields = WeekFields.ISO;
        Map<String, BigDecimal> byWeek = new TreeMap<>();
        for (WorkReport report : reports) {
            LocalDate date = report.getReportDate();
            String key = date.get(weekFields.weekBasedYear()) + "-W"
                    + String.format("%02d", date.get(weekFields.weekOfWeekBasedYear()));
            byWeek.merge(key, report.getCompletedVolume(), BigDecimal::add);
        }
        return byWeek.entrySet().stream().map(entry -> new WeeklyProgress(entry.getKey(), entry.getValue())).toList();
    }

    private static Set<UUID> terminalWorkIds(List<WorkItem> works, List<WorkDependency> dependencies) {
        Set<UUID> withSuccessor = dependencies.stream().map(dependency -> dependency.getPredecessor().getId())
                .collect(Collectors.toSet());
        return works.stream().map(WorkItem::getId).filter(id -> !withSuccessor.contains(id)).collect(Collectors.toSet());
    }

    private WorkItem getWorkEntity(UUID projectId, UUID workId) {
        return workItemRepository.findByIdAndProjectId(workId, projectId)
                .orElseThrow(() -> notFound("Работа не найдена."));
    }

    private Project getProject(UUID projectId) {
        return projectRepository.findById(projectId).orElseThrow(() -> notFound("Проект не найден."));
    }

    private void ensureProjectMember(UUID projectId, UUID userId) {
        if (userId != null && !projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Назначенный пользователь не состоит в проекте.");
        }
    }

    private void assertAssignedOrSupervisor(UUID projectId, UUID actorId, UUID assignedUserId) {
        if (actorId != null && actorId.equals(assignedUserId)) {
            return;
        }
        ProjectRole role = projectMemberRepository.findRoleByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (role != ProjectRole.PROJECT_MANAGER && role != ProjectRole.FOREMAN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к назначенной работе.");
        }
    }

    private void assertDepartmentHeadOwns(UUID projectId, UUID actorId, Department department) {
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (member.getRole() == ProjectRole.DEPARTMENT_HEAD
                && (member.getDepartment() == null || !member.getDepartment().getId().equals(department.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нельзя создавать задачи для другого отдела.");
        }
    }

    private void assertTaskAssigneeOrSupervisor(UUID projectId, UUID actorId, DepartmentTask task) {
        if (actorId != null && actorId.equals(task.getAssigneeUserId())) {
            return;
        }
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, actorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (member.getRole() != ProjectRole.PROJECT_MANAGER
                && member.getRole() != ProjectRole.FOREMAN
                && member.getRole() != ProjectRole.DEPARTMENT_HEAD) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к задаче отдела.");
        }
        if (member.getRole() == ProjectRole.DEPARTMENT_HEAD
                && member.getDepartment() != null
                && !member.getDepartment().getId().equals(task.getDepartment().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Задача относится к другому отделу.");
        }
    }

    private void audit(Project project, UUID actorId, String type, UUID entityId, String action, String details) {
        auditLogRepository.save(AuditLog.builder().project(project).actorUserId(actorId)
                .entityType(type).entityId(entityId).action(action).details(details).build());
    }

    private static void validateDates(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Дата начала не может быть позже даты окончания.");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private record Context(List<WorkItem> works, List<WorkReport> reports,
                           List<DepartmentTask> tasks, List<WorkDependency> dependencies,
                           Map<UUID, Forecast> forecasts) {}
}
