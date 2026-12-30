package com.timecontour.ai.internal.service.risk;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;

public interface RiskExplanationProvider {
    /**
     * Формирует структурированный результат анализа рисков по контексту задачи.
     */
    RiskAnalysisResult explain(RiskContext context);

    /**
     * Возвращает идентификатор настроенного AI-провайдера.
     */
    String name();
}
