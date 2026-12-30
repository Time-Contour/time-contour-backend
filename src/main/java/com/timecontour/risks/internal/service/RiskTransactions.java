package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.risks.internal.dto.ShiftReportRiskJob;
import java.security.*;
import java.time.*;
import java.util.UUID;

public interface RiskTransactions {
    class BudgetExhausted extends RuntimeException {
    }

    /**
     * Резервирует лимит анализа проекта и формирует согласованный снимок входных данных.
     */
    RiskJob prepare(UUID project, UUID task);

    /**
     * Сохраняет проверенные результаты анализа, только если исходные данные задач ещё актуальны.
     */
    void commit(RiskJob job, RiskAnalysisResult result);

    /** Резервирует сменный отчёт и бюджет проекта до вызова AI. */
    ShiftReportRiskJob prepareReport(UUID projectId, UUID reportId);

    /** Сохраняет риски только для актуального отчёта. */
    void commitReport(ShiftReportRiskJob job, RiskAnalysisResult result);
}
