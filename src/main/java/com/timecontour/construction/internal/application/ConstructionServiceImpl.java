package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.dto.*;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

/**
 * Compatibility facade for the REST layer.
 * Business rules live in focused application services.
 */
@Service
public class ConstructionServiceImpl implements ConstructionService {

    private final ProjectQueryService projectQueryService;
    private final WorkApplicationService workApplicationService;
    private final DepartmentTaskApplicationService departmentTaskApplicationService;
    private final RiskApplicationService riskApplicationService;

    public ConstructionServiceImpl(
            ProjectQueryService projectQueryService,
            WorkApplicationService workApplicationService,
            DepartmentTaskApplicationService departmentTaskApplicationService,
            RiskApplicationService riskApplicationService
    ) {
        this.projectQueryService = projectQueryService;
        this.workApplicationService = workApplicationService;
        this.departmentTaskApplicationService = departmentTaskApplicationService;
        this.riskApplicationService = riskApplicationService;
    }

    @Override
    public List<ProjectView> listProjects(UUID userId) {
        return projectQueryService.listProjects(userId);
    }

    @Override
    public OverviewView getOverview(UUID projectId) {
        return projectQueryService.getOverview(projectId);
    }

    @Override
    public List<DepartmentView> listDepartments(UUID projectId) {
        return projectQueryService.listDepartments(projectId);
    }

    @Override
    public List<WorkView> listWorks(UUID projectId) {
        return workApplicationService.listWorks(projectId);
    }

    @Override
    public WorkDetailView getWork(UUID projectId, UUID workId) {
        return workApplicationService.getWork(projectId, workId);
    }

    @Override
    public WorkView createWork(UUID projectId, UUID actorId, WorkCreateRequest request) {
        return workApplicationService.createWork(projectId, actorId, request);
    }

    @Override
    public ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request) {
        return workApplicationService.addReport(projectId, workId, actorId, request);
    }

    @Override
    public void submitForReview(UUID projectId, UUID workId, UUID actorId) {
        workApplicationService.submitForReview(projectId, workId, actorId);
    }

    @Override
    public void acceptWork(UUID projectId, UUID workId, UUID actorId) {
        workApplicationService.acceptWork(projectId, workId, actorId);
    }

    @Override
    public void returnWork(UUID projectId, UUID workId, UUID actorId, String comment) {
        workApplicationService.returnWork(projectId, workId, actorId, comment);
    }

    @Override
    public List<DepartmentTaskView> listDepartmentTasks(UUID projectId) {
        return departmentTaskApplicationService.listDepartmentTasks(projectId);
    }

    @Override
    public DepartmentTaskView createDepartmentTask(
            UUID projectId,
            UUID actorId,
            DepartmentTaskCreateRequest request
    ) {
        return departmentTaskApplicationService.createDepartmentTask(projectId, actorId, request);
    }

    @Override
    public DepartmentTaskView updateDepartmentTask(
            UUID projectId,
            UUID taskId,
            UUID actorId,
            DepartmentTaskUpdateRequest request
    ) {
        return departmentTaskApplicationService.updateDepartmentTask(projectId, taskId, actorId, request);
    }

    @Override
    public List<WorkView> listRisks(UUID projectId) {
        return riskApplicationService.listRisks(projectId);
    }

    @Override
    public RiskAnalysisView analyzeRisk(UUID projectId, UUID workId) {
        return riskApplicationService.analyzeRisk(projectId, workId);
    }

    @Override
    public RiskDecisionView createRiskDecision(
            UUID projectId,
            UUID workId,
            UUID actorId,
            RiskDecisionRequest request
    ) {
        return riskApplicationService.createRiskDecision(projectId, workId, actorId, request);
    }

    @Override
    public ReportsView getReports(UUID projectId) {
        return projectQueryService.getReports(projectId);
    }
}
