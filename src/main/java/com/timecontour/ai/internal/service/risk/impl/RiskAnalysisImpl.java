package com.timecontour.ai.internal.service.risk.impl;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.internal.NetworkGuard;
import com.timecontour.ai.internal.service.risk.RiskExplanationProvider;
import com.timecontour.ai.internal.service.risk.RiskSchema;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class RiskAnalysisImpl implements RiskAnalysis {
    private final RiskExplanationProvider riskExplanationProvider;

    private final ObjectMapper objectMapper;

    /**
     * Возвращает настроенный провайдер анализа рисков.
     */
    public String provider() {
        return riskExplanationProvider.name();
    }

    /**
     * Получает и проверяет результат анализа рисков по переданным данным задач.
     */
    @Transactional(propagation = Propagation.NEVER)
    public RiskAnalysisResult analyze(RiskContext context) {
        NetworkGuard.check();
        RiskAnalysisResult result = riskExplanationProvider.explain(context);
        RiskSchema.validate(objectMapper.writeValueAsString(result));
        Set<UUID> ids = context.tasks().stream().map(RiskTaskFact::id).collect(Collectors.toSet());
        for (RiskFinding risk : result.risks()) {
            if (!ids.containsAll(risk.causeTaskIds()) || !ids.containsAll(risk.affectedTaskIds())) {
                throw new IllegalStateException("Неизвестная задача в ответе");
            }
        }
        return result;
    }
}
