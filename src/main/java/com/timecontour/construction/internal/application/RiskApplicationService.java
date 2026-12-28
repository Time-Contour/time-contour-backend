package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.application.port.in.RiskUseCases;
import com.timecontour.construction.internal.domain.RiskLevel;
import com.timecontour.construction.internal.domain.RiskDecision;
import com.timecontour.construction.internal.domain.WorkItem;
import com.timecontour.construction.internal.domain.WorkReport;
import com.timecontour.construction.internal.dto.RecommendedAction;
import com.timecontour.construction.internal.dto.RiskAnalysisView;
import com.timecontour.construction.internal.dto.RiskDecisionRequest;
import com.timecontour.construction.internal.dto.RiskDecisionView;
import com.timecontour.construction.internal.dto.WorkView;
import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;
import com.timecontour.construction.internal.application.port.out.RiskDecisionStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class RiskApplicationService implements RiskUseCases {

    private final RiskDecisionStore riskDecisionRepository;
    private final ConstructionContextLoader contextLoader;
    private final ConstructionViewMapper viewMapper;
    private final ProjectMembershipPolicy membershipPolicy;
    private final AuditLogService auditLogService;
    private final RiskInsightService riskInsightService;

    public RiskApplicationService(
            RiskDecisionStore riskDecisionRepository,
            ConstructionContextLoader contextLoader,
            ConstructionViewMapper viewMapper,
            ProjectMembershipPolicy membershipPolicy,
            AuditLogService auditLogService,
            RiskInsightService riskInsightService
    ) {
        this.riskDecisionRepository = riskDecisionRepository;
        this.contextLoader = contextLoader;
        this.viewMapper = viewMapper;
        this.membershipPolicy = membershipPolicy;
        this.auditLogService = auditLogService;
        this.riskInsightService = riskInsightService;
    }

    @Override
    public List<WorkView> listRisks(UUID projectId) {
        return viewMapper.toWorkViews(contextLoader.load(projectId)).stream()
                .filter(work -> work.riskLevel() != RiskLevel.LOW)
                .sorted(Comparator.comparingLong(WorkView::delayWorkingDays).reversed())
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RiskAnalysisView analyzeRisk(UUID projectId, UUID workId) {
        ConstructionContext context = contextLoader.load(projectId);
        WorkItem work = context.works().stream()
                .filter(item -> item.getId().equals(workId))
                .findFirst()
                .orElseThrow(() -> new ConstructionNotFoundException("Работа не найдена."));
        WorkView workView = viewMapper.toWorkView(work, context);

        List<String> dependentWorks = context.dependencies().stream()
                .filter(dependency -> dependency.getPredecessor().getId().equals(workId))
                .map(dependency -> dependency.getSuccessor().getCode() + " — " + dependency.getSuccessor().getTitle())
                .toList();
        List<String> recentStopReasons = context.reports().stream()
                .filter(report -> report.getWorkItem().getId().equals(workId))
                .sorted(Comparator.comparing(WorkReport::getReportDate).reversed())
                .limit(5)
                .map(report -> report.getDowntimeReason() == null
                        ? report.getComment()
                        : report.getDowntimeReason())
                .filter(reason -> reason != null && !reason.isBlank())
                .toList();

        RiskContext riskContext = new RiskContext(
                work.getCode(),
                work.getTitle(),
                workView.riskLevel().name(),
                work.getPlanEndDate(),
                workView.forecastEndDate(),
                workView.delayWorkingDays(),
                work.getPlannedVolume().subtract(work.getCompletedVolume()).max(BigDecimal.ZERO),
                work.getUnit(),
                workView.averageDailyOutput(),
                workView.requiredDailyOutput(),
                workView.riskReasons(),
                recentStopReasons,
                dependentWorks
        );
        RiskInsight insight = riskInsightService.explain(riskContext);
        List<RecommendedAction> recommendations = insight.recommendedActions().stream()
                .map(action -> new RecommendedAction(
                        action.title(),
                        action.reason(),
                        action.responsibleRole(),
                        action.dueInDays()
                ))
                .toList();

        return new RiskAnalysisView(
                workView,
                insight.summary(),
                insight.causes(),
                recommendations,
                insight.source(),
                insight.analyzedAt()
        );
    }

    @Transactional
    @Override
    public RiskDecisionView createRiskDecision(
            UUID projectId,
            UUID workId,
            UUID actorId,
            RiskDecisionRequest request
    ) {
        var project = contextLoader.requireProject(projectId);
        WorkItem work = contextLoader.requireWork(projectId, workId);
        membershipPolicy.ensureMember(projectId, request.responsibleUserId());

        RiskDecision decision = RiskDecision.builder()
                .project(project)
                .workItem(work)
                .authorUserId(actorId)
                .decision(request.decision().strip())
                .action(request.action().strip())
                .responsibleUserId(request.responsibleUserId())
                .followUpDate(request.followUpDate())
                .build();
        riskDecisionRepository.saveAndFlush(decision);
        auditLogService.record(project, actorId, "RISK_DECISION", decision.getId(), "CREATED", decision.getAction());

        return new RiskDecisionView(
                decision.getId(),
                work.getCode(),
                decision.getDecision(),
                decision.getAction(),
                decision.getResponsibleUserId(),
                decision.getFollowUpDate(),
                actorId,
                decision.getCreatedAt()
        );
    }
}
