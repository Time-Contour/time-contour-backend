package com.timecontour.ai.api;

import com.timecontour.ai.api.dto.RiskAnalysisResult;

import java.util.*;

public interface RiskAnalysis {

    /**
     * Получает и проверяет результат анализа рисков по переданным данным задач.
     */
    RiskAnalysisResult analyze(RiskContext context);

    /**
     * Возвращает настроенный провайдер анализа рисков.
     */
    String provider();
}
