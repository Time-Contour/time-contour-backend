package com.timecontour.construction.internal.dto;

import com.timecontour.construction.internal.domain.DepartmentTaskStatus;
import com.timecontour.construction.internal.domain.ProjectRole;
import com.timecontour.construction.internal.domain.RiskLevel;
import com.timecontour.construction.internal.domain.WorkStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ConstructionDtos {
    private ConstructionDtos() {
    }

    public record ProjectView(UUID id, String code, String name, String location,
                              LocalDate planStartDate, LocalDate planEndDate, ProjectRole role,
                              UUID departmentId) {}

    public record OverviewView(ProjectView project, long totalWorks, long activeWorks, long worksAtRisk,
                                long blockedDepartmentTasks, LocalDate forecastEndDate,
                                long projectedDelayWorkingDays, List<WorkView> criticalWorks,
                                List<DepartmentTaskView> urgentTasks, List<WeeklyProgress> progress) {}

    public record WorkView(UUID id, String code, String title, String location, String unit,
                           BigDecimal plannedVolume, BigDecimal completedVolume, int progressPercent,
                           LocalDate planStartDate, LocalDate planEndDate, LocalDate forecastEndDate,
                           long delayWorkingDays, BigDecimal averageDailyOutput, BigDecimal requiredDailyOutput,
                           WorkStatus status, RiskLevel riskLevel, String readiness, String crewName,
                           boolean crewConflict, List<String> riskReasons) {}

    public record WorkDetailView(WorkView work, List<ReportView> reports, List<String> predecessorWorks,
                                 List<String> successorWorks, List<DepartmentTaskView> linkedTasks) {}

    public record WorkCreateRequest(@NotBlank @Size(max = 40) String code,
                                    @NotBlank @Size(max = 220) String title,
                                    @Size(max = 1500) String description,
                                    @Size(max = 180) String location,
                                    @NotBlank @Size(max = 24) String unit,
                                    @NotNull @DecimalMin("0.001") BigDecimal plannedVolume,
                                    @NotNull LocalDate planStartDate,
                                    @NotNull LocalDate planEndDate,
                                    UUID responsibleUserId, UUID brigadierUserId,
                                    @Size(max = 120) String crewName) {}

    public record WorkReportRequest(@NotNull @PastOrPresent LocalDate reportDate,
                                    @NotNull @DecimalMin("0.001") BigDecimal completedVolume,
                                    @NotNull @Min(1) Integer workerCount,
                                    @NotNull @DecimalMin("0.0") BigDecimal downtimeHours,
                                    @Size(max = 300) String downtimeReason,
                                    @Size(max = 1200) String comment) {}

    public record ReportView(UUID id, String workCode, String workTitle, LocalDate reportDate,
                             BigDecimal completedVolume, Integer workerCount, BigDecimal downtimeHours,
                             String downtimeReason, String comment, UUID authorUserId, Instant createdAt) {}

    public record DepartmentView(UUID id, String code, String name) {}

    public record DepartmentTaskView(UUID id, UUID departmentId, String departmentName, String title,
                                     String description, LocalDate dueDate, LocalDate expectedReadyDate,
                                     DepartmentTaskStatus status, UUID assigneeUserId, String blockerReason,
                                     List<String> linkedWorkCodes) {}

    public record DepartmentTaskCreateRequest(@NotNull UUID departmentId,
                                              @NotBlank @Size(max = 220) String title,
                                              @Size(max = 1200) String description,
                                              @NotNull LocalDate dueDate, LocalDate expectedReadyDate,
                                              UUID assigneeUserId, @NotEmpty List<UUID> workIds) {}

    public record DepartmentTaskUpdateRequest(@NotNull DepartmentTaskStatus status,
                                              LocalDate expectedReadyDate,
                                              @Size(max = 500) String blockerReason) {}

    public record RecommendedAction(String title, String reason, String responsibleRole, int dueInDays) {}

    public record RiskAnalysisView(WorkView work, String summary, List<String> causes,
                                   List<RecommendedAction> recommendedActions, String source, Instant analyzedAt) {}

    public record ReturnWorkRequest(@Size(max = 1000) String comment) {}

    public record RiskDecisionRequest(@NotBlank @Size(max = 500) String decision,
                                      @NotBlank @Size(max = 1000) String action,
                                      UUID responsibleUserId, LocalDate followUpDate) {}

    public record RiskDecisionView(UUID id, String workCode, String decision, String action,
                                   UUID responsibleUserId, LocalDate followUpDate,
                                   UUID authorUserId, Instant createdAt) {}

    public record WeeklyProgress(String week, BigDecimal completedVolume) {}

    public record ReportsView(long reportCount, BigDecimal completedVolume, BigDecimal downtimeHours,
                              long reportedWorkCount, List<ReportView> latestReports,
                              List<WeeklyProgress> weeklyProgress) {}
}
