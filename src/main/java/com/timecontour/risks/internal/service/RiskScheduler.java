package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.risks.internal.dto.RiskJob;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskScheduler {
    private final ProjectAccess projectAccess;
    private final RiskTransactions riskTransactions;
    private final RiskAnalysis riskAnalysis;

    @Configuration
    @ConditionalOnProperty(name = "app.scheduling", matchIfMissing = true)
    @EnableScheduling
    static class Schedule {
    }

    /**
     * Выполняет не более одного AI-вызова для каждого проекта за один обход.
     */
    @Scheduled(fixedDelayString = "${app.risk.schedule.fixed-delay}",
        initialDelayString = "${app.risk.schedule.initial-delay}")
    public void run() {
        for (UUID projectId : projectAccess.projectIds()) {
            analyzeProject(projectId);
        }
    }

    /**
     * Резервирует общий пакет, вызывает провайдера вне транзакции,
     * затем атомарно фиксирует результат или ошибку.
     */
    private void analyzeProject(UUID projectId) {
        RiskJob job = null;
        try {
            job = riskTransactions.prepare(projectId);
            if (job == null) {
                return;
            }
            RiskAnalysisResult result = riskAnalysis.analyze(job.input());
            riskTransactions.commit(job, result);
        } catch (RiskTransactions.BudgetExhausted exhausted) {
            log.debug("Risk analysis budget exhausted project={}", projectId);
        } catch (RuntimeException error) {
            log.warn("Risk analysis project={} error={}", projectId, error.getClass().getSimpleName());
            if (job != null) {
                try {
                    riskTransactions.failed(job);
                } catch (RuntimeException releaseError) {
                    // При недоступной БД аренда будет восстановлена следующим обходом.
                    log.warn("Risk analysis release project={} error={}", projectId, releaseError.getClass().getSimpleName());
                }
            }
        }
    }
}
