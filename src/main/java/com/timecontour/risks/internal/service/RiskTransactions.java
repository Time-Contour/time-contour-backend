package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.risks.internal.dto.RiskJob;
import java.util.UUID;

public interface RiskTransactions {
    class BudgetExhausted extends RuntimeException {
    }

    /**
     * Резервирует лимит анализа проекта и формирует согласованный снимок входных данных.
     */
    RiskJob prepare(UUID projectId);

    /**
     * Сохраняет проверенные результаты анализа, только если исходные данные задач ещё актуальны.
     */
    void commit(RiskJob job, RiskAnalysisResult result);

    /** Фиксирует ошибку только для резервирований данного пакета. */
    void failed(RiskJob job);
}
