package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.dto.ConstructionDtos.*;

import java.util.List;
import java.util.UUID;

public interface ConstructionService {
    List<ProjectView> listProjects(UUID userId);
    OverviewView getOverview(UUID projectId);
    List<DepartmentView> listDepartments(UUID projectId);
    List<WorkView> listWorks(UUID projectId);
    WorkDetailView getWork(UUID projectId, UUID workId);
    WorkView createWork(UUID projectId, UUID actorId, WorkCreateRequest request);
    ReportView addReport(UUID projectId, UUID workId, UUID actorId, WorkReportRequest request);
    void submitForReview(UUID projectId, UUID workId, UUID actorId);
    void acceptWork(UUID projectId, UUID workId, UUID actorId);
    void returnWork(UUID projectId, UUID workId, UUID actorId, String comment);
    List<DepartmentTaskView> listDepartmentTasks(UUID projectId);
    DepartmentTaskView createDepartmentTask(UUID projectId, UUID actorId, DepartmentTaskCreateRequest request);
    DepartmentTaskView updateDepartmentTask(UUID projectId, UUID taskId, UUID actorId, DepartmentTaskUpdateRequest request);
    List<WorkView> listRisks(UUID projectId);
    RiskAnalysisView analyzeRisk(UUID projectId, UUID workId);
    RiskDecisionView createRiskDecision(UUID projectId, UUID workId, UUID actorId, RiskDecisionRequest request);
    ReportsView getReports(UUID projectId);
}
