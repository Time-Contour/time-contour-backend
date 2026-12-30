package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.risks.internal.dto.RiskJob;

import java.util.UUID;

public interface RiskTransactions {
    class BudgetExhausted extends RuntimeException {
    }

    /**
     * Резервирует готовые задачи и отчёты проекта и одну единицу его AI-квоты в общей транзакции.
     *
     * @param projectId идентификатор проекта
     * @return подготовленный пакет анализа или {@code null}, если готовых элементов нет
     * @throws BudgetExhausted если суточная квота проекта исчерпана
     */
    RiskJob prepare(UUID projectId);

    /**
     * Сохраняет риски и завершает оба резервирования только при актуальности всего исходного пакета.
     *
     * @param job пакет с независимыми маркерами задач и отчётов
     * @param result проверенный результат AI
     */
    void commit(RiskJob job, RiskAnalysisResult result);

    /**
     * Фиксирует ошибку только для резервирований данного пакета.
     */
    void failed(RiskJob job);
}
