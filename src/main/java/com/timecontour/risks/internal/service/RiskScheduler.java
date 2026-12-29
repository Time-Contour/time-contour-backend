package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.dto.TaskSnapshot;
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
    private final ProjectAccess projects;
    private final TaskFacade tasks;
    private final RiskTransactions transactions;
    private final RiskAnalysis ai;

    @Configuration
    @ConditionalOnProperty(name = "app.scheduling", matchIfMissing = true)
    @EnableScheduling
    static class Schedule {
    }

    /**
     * Processes eligible task groups, handling failures and respecting project budgets.
     */
    @Scheduled(fixedDelayString = "${app.risk.schedule.fixed-delay}",
        initialDelayString = "${app.risk.schedule.initial-delay}")
    public void run() {
        for (UUID projectId : projects.projectIds()) {
            analyzeProject(projectId);
        }
    }

    /**
     * Processes each connected task group once during this project scan.
     */
    private void analyzeProject(UUID projectId) {
        Set<UUID> handledTaskIds = new HashSet<>();
        for (UUID taskId : tasks.candidates(projectId)) {
            if (handledTaskIds.contains(taskId)) {
                continue;
            }

            RiskJob job = null;
            try {
                job = transactions.prepare(projectId, taskId);
                if (job == null) {
                    continue;
                }

                for (TaskSnapshot snapshot : job.claim().group()) {
                    handledTaskIds.add(snapshot.id());
                }
                RiskAnalysisResult result = ai.analyze(job.input());
                transactions.commit(job, result);
            } catch (RiskTransactions.BudgetExhausted exhausted) {
                break;
            } catch (RuntimeException error) {
                log.warn("Risk analysis project={} task={} error={}", projectId, taskId,
                    error.getClass().getSimpleName());
                if (job != null) {
                    tasks.failed(job.claim());
                }
            }
        }
    }
}
