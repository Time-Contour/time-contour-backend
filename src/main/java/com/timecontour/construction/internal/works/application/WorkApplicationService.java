package com.timecontour.construction.internal.works.application;

import com.timecontour.construction.internal.application.AuditLogService;
import com.timecontour.construction.internal.application.ConstructionConflictException;
import com.timecontour.construction.internal.application.ConstructionContext;
import com.timecontour.construction.internal.application.ConstructionContextLoader;
import com.timecontour.construction.internal.application.ConstructionNotFoundException;
import com.timecontour.construction.internal.application.ConstructionValidationException;
import com.timecontour.construction.internal.application.ConstructionViewMapper;
import com.timecontour.construction.internal.projects.application.ProjectMembershipPolicy;
import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.risks.application.port.in.RiskUseCases;
import com.timecontour.construction.internal.works.application.port.in.WorkUseCases;
import com.timecontour.construction.internal.works.application.port.out.WorkItemStore;
import com.timecontour.construction.internal.works.application.port.out.WorkReportStore;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;
import com.timecontour.construction.internal.works.domain.WorkStatus;
import com.timecontour.construction.internal.works.dto.ReportView;
import com.timecontour.construction.internal.works.dto.WorkCreateRequest;
import com.timecontour.construction.internal.works.dto.WorkDetailView;
import com.timecontour.construction.internal.works.dto.WorkReportRequest;
import com.timecontour.construction.internal.works.dto.WorkView;
import com.timecontour.notifications.api.NotificationCommands;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class WorkApplicationService implements WorkUseCases {

    private final WorkItemStore workItemRepository;
    private final WorkReportStore workReportRepository;
    private final ConstructionContextLoader contextLoader;
    private final ConstructionViewMapper viewMapper;
    private final ProjectMembershipPolicy membershipPolicy;
    private final AuditLogService auditLogService;
    private final RiskUseCases riskUseCases;
    private final ProjectMemberStore projectMemberStore;
    private final NotificationCommands notificationCommands;

    public WorkApplicationService(
            WorkItemStore workItemRepository,
            WorkReportStore workReportRepository,
            ConstructionContextLoader contextLoader,
            ConstructionViewMapper viewMapper,
            ProjectMembershipPolicy membershipPolicy,
            AuditLogService auditLogService,
            RiskUseCases riskUseCases,
            ProjectMemberStore projectMemberStore,
            NotificationCommands notificationCommands
    ) {
        this.workItemRepository = workItemRepository;
        this.workReportRepository = workReportRepository;
        this.contextLoader = contextLoader;
        this.viewMapper = viewMapper;
        this.membershipPolicy = membershipPolicy;
        this.auditLogService = auditLogService;
        this.riskUseCases = riskUseCases;
        this.projectMemberStore = projectMemberStore;
        this.notificationCommands = notificationCommands;
    }

    @Override
    public List<WorkView> listWorks(UUID projectId) {
        return viewMapper.toWorkViews(contextLoader.load(projectId));
    }

    @Override
    public WorkDetailView getWork(UUID projectId, UUID workId) {
        ConstructionContext context = contextLoader.load(projectId);
        WorkItem work = context.works().stream()
                .filter(item -> item.getId().equals(workId))
                .findFirst()
                .orElseThrow(() -> new ConstructionNotFoundException("Работа не найдена."));
        return viewMapper.toWorkDetailView(work, context);
    }

    @Transactional
    @Override
    public WorkView createWork(UUID projectId, UUID actorId, WorkCreateRequest request) {
        Project project = contextLoader.requireProject(projectId);
        validateDates(request);
        String code = request.code().strip();
        if (workItemRepository.findByProjectIdAndCode(projectId, code).isPresent()) {
            throw new ConstructionConflictException("Код работы уже используется в проекте.");
        }
        membershipPolicy.ensureMember(projectId, request.responsibleUserId());
        membershipPolicy.ensureMember(projectId, request.brigadierUserId());

        WorkItem work = WorkItem.builder()
                .project(project)
                .code(code)
                .title(request.title().strip())
                .description(trimToNull(request.description()))
                .location(trimToNull(request.location()))
                .unit(request.unit().strip())
                .plannedVolume(request.plannedVolume())
                .completedVolume(BigDecimal.ZERO)
                .planStartDate(request.planStartDate())
                .planEndDate(request.planEndDate())
                .status(WorkStatus.PLANNED)
                .responsibleUserId(request.responsibleUserId())
                .brigadierUserId(request.brigadierUserId())
                .crewName(trimToNull(request.crewName()))
                .build();

        try {
            workItemRepository.saveAndFlush(work);
        } catch (DataIntegrityViolationException exception) {
            throw new ConstructionConflictException("Работа с таким кодом уже существует в проекте.", exception);
        }
        auditLogService.record(project, actorId, "WORK", work.getId(), "CREATED", work.getCode());

        ConstructionContext updatedContext = contextLoader.load(projectId);
        return viewMapper.toWorkView(work, updatedContext);
    }

    @Transactional
    @Override
    public ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        membershipPolicy.assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());
        boolean wasAtRisk = riskUseCases.listRisks(projectId).stream()
                .anyMatch(item -> item.id().equals(workId));

        WorkReport report = WorkReport.builder()
                .workItem(work)
                .authorUserId(actorId)
                .reportDate(request.reportDate())
                .completedVolume(request.completedVolume())
                .workerCount(request.workerCount())
                .downtimeHours(request.downtimeHours())
                .downtimeReason(trimToNull(request.downtimeReason()))
                .comment(trimToNull(request.comment()))
                .build();

        work.recordProgress(request.completedVolume());
        workItemRepository.save(work);
        workReportRepository.save(report);
        auditLogService.record(
                work.getProject(),
                actorId,
                "WORK_REPORT",
                report.getId(),
                "CREATED",
                "Сменный отчёт по работе " + work.getCode()
        );

        boolean isAtRisk = riskUseCases.listRisks(projectId).stream()
                .anyMatch(item -> item.id().equals(workId));
        if (!wasAtRisk && isAtRisk) {
            String message = "Обнаружен новый риск по работе «" + work.getCode() + " — " + work.getTitle() + "». Проверьте причины и прогноз.";
            projectMemberStore.findByProjectId(projectId).stream()
                    .map(member -> member.getUserId())
                    .filter(memberId -> !memberId.equals(actorId))
                    .forEach(memberId -> notificationCommands.notifyUser(memberId, message, "error"));
        }

        return viewMapper.toReportView(report);
    }

    @Transactional
    @Override
    public void submitForReview(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        membershipPolicy.assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());

        work.submitForReview();
        workItemRepository.save(work);
        auditLogService.record(work.getProject(), actorId, "WORK", workId, "SUBMITTED_FOR_REVIEW", work.getCode());
    }

    @Transactional
    @Override
    public void acceptWork(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        work.accept();
        workItemRepository.save(work);
        auditLogService.record(work.getProject(), actorId, "WORK", workId, "ACCEPTED", work.getCode());
    }

    @Transactional
    @Override
    public void returnWork(UUID projectId, UUID workId, UUID actorId, String comment) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        work.returnForRevision(comment);
        workItemRepository.save(work);
        auditLogService.record(work.getProject(), actorId, "WORK", workId, "RETURNED_FOR_REVISION", trimToNull(comment));
    }

    private static void validateDates(WorkCreateRequest request) {
        if (request.planStartDate().isAfter(request.planEndDate())) {
            throw new ConstructionValidationException(
                    "Дата начала не может быть позже даты окончания."
            );
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
