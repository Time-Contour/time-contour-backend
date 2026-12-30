package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.risks.internal.dto.ShiftReportRiskJob;
import com.timecontour.reports.api.ShiftReportAnalysis;
import com.timecontour.tasks.api.TaskFacade;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskScheduler {
    private final ProjectAccess projectAccess;
    private final TaskFacade taskFacade;
    private final ShiftReportAnalysis shiftReportAnalysis;
    private final RiskTransactions riskTransactions;
    private final RiskAnalysis riskAnalysis;

    @Configuration
    @ConditionalOnProperty(name = "app.scheduling", matchIfMissing = true)
    @EnableScheduling
    static class Schedule {
    }

    /**
     * Обрабатывает подходящие группы задач с учётом ошибок и лимитов проектов.
     */
    @Scheduled(fixedDelayString = "${app.risk.schedule.fixed-delay}",
        initialDelayString = "${app.risk.schedule.initial-delay}")
    public void run() {
        for (UUID projectId : projectAccess.projectIds()) {
            analyzeReports(projectId);
            analyzeProject(projectId);
        }
    }

    /**
     * Обрабатывает каждую связанную группу задач один раз за обход проекта.
     */
    private void analyzeProject(UUID projectId) {
        Set<UUID> handledTaskIds = new HashSet<>();
        for (UUID taskId : taskFacade.candidates(projectId)) {
            if (handledTaskIds.contains(taskId)) {
                continue;
            }

            RiskJob job = null;
            try {
                job = riskTransactions.prepare(projectId, taskId);
                if (job == null) {
                    continue;
                }

                handledTaskIds.addAll(job.claim().reservedTaskIds());
                RiskAnalysisResult result = riskAnalysis.analyze(job.input());
                riskTransactions.commit(job, result);
            } catch (RiskTransactions.BudgetExhausted exhausted) {
                break;
            } catch (RuntimeException error) {
                log.warn("Risk analysis project={} task={} error={}", projectId, taskId,
                    error.getClass().getSimpleName());
                if (job != null) {
                    taskFacade.failed(job.claim());
                }
            }
        }
    }

    /** Обрабатывает отчёты независимо от состояния и резервирования задач. */
    private void analyzeReports(UUID projectId) {
        for (UUID reportId : shiftReportAnalysis.candidates(projectId)) {
            ShiftReportRiskJob job = null;
            try {
                job = riskTransactions.prepareReport(projectId, reportId);
                if (job != null) {
                    riskTransactions.commitReport(job, riskAnalysis.analyze(job.input()));
                }
            } catch (RiskTransactions.BudgetExhausted exhausted) {
                break;
            } catch (RuntimeException error) {
                log.warn("Shift report analysis project={} report={} error={}", projectId, reportId,
                    error.getClass().getSimpleName());
                if (job != null) {
                    shiftReportAnalysis.failed(job.claim());
                }
            }
        }
    }
}
