package com.timecontour.construction.internal.risk;

import com.timecontour.construction.internal.dto.ConstructionDtos.RecommendedAction;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class RiskInsightService {
    private final RiskExplanationProvider provider;
    private final Clock clock;

    public RiskInsightService(RiskExplanationProvider provider, Clock clock) {
        this.provider = provider;
        this.clock = clock;
    }

    public RiskInsight explain(RiskContext context) {
        try {
            return provider.explain(context);
        } catch (RuntimeException exception) {
            return fallback(context);
        }
    }

    private RiskInsight fallback(RiskContext context) {
        List<String> causes = context.ruleReasons().isEmpty()
                ? List.of("Система не выявила подтверждённых причин отклонения.")
                : context.ruleReasons();
        List<RecommendedAction> actions = context.delayWorkingDays() > 0
                ? List.of(new RecommendedAction("Проверить критические блокировки",
                        "Сверить ожидаемые даты обеспечения и доступность исполнителей.", "FOREMAN", 1))
                : List.of(new RecommendedAction("Продолжить контроль факта",
                        "Добавьте следующий сменный отчёт для уточнения прогноза.", "BRIGADIER", 1));
        return new RiskInsight("Числовой прогноз рассчитан системой по плану, отчётам и зависимостям. "
                + "AI-объяснение временно недоступно; показана резервная рекомендация.",
                causes, actions, "RULES_FALLBACK", Instant.now(clock));
    }
}
