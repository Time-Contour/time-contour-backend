package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.application.port.in.WorkUseCases;
import com.timecontour.construction.internal.domain.Project;
import com.timecontour.construction.internal.domain.WorkItem;
import com.timecontour.construction.internal.domain.WorkReport;
import com.timecontour.construction.internal.domain.WorkStatus;
import com.timecontour.construction.internal.dto.ReportView;
import com.timecontour.construction.internal.dto.WorkCreateRequest;
import com.timecontour.construction.internal.dto.WorkDetailView;
import com.timecontour.construction.internal.dto.WorkReportRequest;
import com.timecontour.construction.internal.dto.WorkView;
import com.timecontour.construction.internal.application.port.out.WorkItemStore;
import com.timecontour.construction.internal.application.port.out.WorkReportStore;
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

    public WorkApplicationService(
            WorkItemStore workItemRepository,
            WorkReportStore workReportRepository,
            ConstructionContextLoader contextLoader,
            ConstructionViewMapper viewMapper,
            ProjectMembershipPolicy membershipPolicy,
            AuditLogService auditLogService
    ) {
        this.workItemRepository = workItemRepository;
        this.workReportRepository = workReportRepository;
        this.contextLoader = contextLoader;
        this.viewMapper = viewMapper;
        this.membershipPolicy = membershipPolicy;
        this.auditLogService = auditLogService;
    }

    public List<WorkView> listWorks(UUID projectId) {
        return viewMapper.toWorkViews(contextLoader.load(projectId));
    }

    public WorkDetailView getWork(UUID projectId, UUID workId) {
        ConstructionContext context = contextLoader.load(projectId);
        WorkItem work = context.works().stream()
                .filter(item -> item.getId().equals(workId))
                .findFirst()
                .orElseThrow(() -> new ConstructionNotFoundException("Работа не найдена."));
        return viewMapper.toWorkDetailView(work, context);
    }

    @Transactional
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
    public ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        membershipPolicy.assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());

        if (work.getStatus() == WorkStatus.ON_REVIEW || work.getStatus() == WorkStatus.ACCEPTED) {
            throw new ConstructionConflictException("Нельзя добавлять отчёт после передачи работы на приёмку.");
        }

        BigDecimal updatedCompletedVolume = work.getCompletedVolume().add(request.completedVolume());
        if (updatedCompletedVolume.compareTo(work.getPlannedVolume()) > 0) {
            throw new ConstructionValidationException(
                    "Объём отчёта превышает оставшийся объём работы."
            );
        }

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

        work.setCompletedVolume(updatedCompletedVolume);
        work.setStatus(WorkStatus.IN_PROGRESS);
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

        return viewMapper.toReportView(report);
    }

    @Transactional
    public void submitForReview(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        membershipPolicy.assertAssignedOrSupervisor(projectId, actorId, work.getBrigadierUserId());

        if (work.getCompletedVolume().compareTo(work.getPlannedVolume()) < 0) {
            throw new ConstructionConflictException("Нельзя передать на приёмку незавершённый объём.");
        }
        if (work.getStatus() == WorkStatus.ACCEPTED || work.getStatus() == WorkStatus.ON_REVIEW) {
            throw new ConstructionConflictException("Работа уже передана на приёмку или принята.");
        }

        work.setStatus(WorkStatus.ON_REVIEW);
        workItemRepository.save(work);
        auditLogService.record(work.getProject(), actorId, "WORK", workId, "SUBMITTED_FOR_REVIEW", work.getCode());
    }

    @Transactional
    public void acceptWork(UUID projectId, UUID workId, UUID actorId) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        if (work.getStatus() != WorkStatus.ON_REVIEW) {
            throw new ConstructionConflictException("Работа не находится на приёмке.");
        }

        work.setStatus(WorkStatus.ACCEPTED);
        work.setReviewComment(null);
        workItemRepository.save(work);
        auditLogService.record(work.getProject(), actorId, "WORK", workId, "ACCEPTED", work.getCode());
    }

    @Transactional
    public void returnWork(UUID projectId, UUID workId, UUID actorId, String comment) {
        WorkItem work = contextLoader.requireWork(projectId, workId);
        if (work.getStatus() != WorkStatus.ON_REVIEW) {
            throw new ConstructionConflictException("Работа не находится на приёмке.");
        }

        work.setStatus(WorkStatus.IN_PROGRESS);
        work.setReviewComment(trimToNull(comment));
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
