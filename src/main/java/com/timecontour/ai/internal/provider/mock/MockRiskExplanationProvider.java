package com.timecontour.ai.internal.provider.mock;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.ai.api.dto.RiskRecommendation;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.internal.service.risk.RiskExplanationProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
class MockRiskExplanationProvider implements RiskExplanationProvider {
    private static final int MAX_SCHEMA_ITEMS = 16;

    /**
     * Возвращает идентификатор настроенного AI-провайдера.
     */
    public String name() {
        return "LOCAL_MOCK";
    }

    /**
     * Формирует структурированный результат анализа рисков по контексту задачи.
     */
    public RiskAnalysisResult explain(RiskContext context) {
        ArrayList<RiskFinding> findings = new ArrayList<RiskFinding>();
        for (RiskTaskFact task : context.tasks()) {
            if (Set.of("COMPLETED", "ACCEPTED").contains(task.status())) {
                continue;
            }
            boolean blocked = "BLOCKED".equals(task.status());
            boolean late = task.overdue();
            if (!blocked && !late) {
                continue;
            }
            ArrayList<UUID> affected = new ArrayList<UUID>();
            affected.add(task.id());
            context.tasks().stream().filter(t -> task.related().contains(t.id()))
                .filter(t -> !Set.of("COMPLETED", "ACCEPTED").contains(t.status()))
                .limit(MAX_SCHEMA_ITEMS - 1).map(RiskTaskFact::id).forEach(affected::add);
            findings.add(new RiskFinding(blocked ? "SUPPLY" : "SCHEDULE", List.of(task.id()), affected, "HIGH",
                "Возможная задержка · " + task.code(),
                "LOCAL_MOCK · Срок задачи под угрозой. Влияние на связанные задачи предположительное.",
                List.of(blocked ? "Задача заблокирована" : "Прогноз или текущая дата позже плана"),
                "Есть риск переноса связанных работ.",
                List.of(new RiskRecommendation("Уточнить срок готовности", "PROJECT_MANAGER"))));
        }
        return new RiskAnalysisResult(findings.stream().limit(MAX_SCHEMA_ITEMS).toList());
    }
}
