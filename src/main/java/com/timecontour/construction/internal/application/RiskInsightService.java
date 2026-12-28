package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.application.port.out.RiskExplanationProvider;
import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;
import com.timecontour.construction.internal.risk.RiskRecommendation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Slf4j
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
            log.warn("Risk explanation provider failed ({}); using deterministic fallback.",
                    exception.getClass().getSimpleName());
            return fallback(context);
        }
    }

    private RiskInsight fallback(RiskContext context) {
        List<String> causes = context.ruleReasons().isEmpty()
                ? List.of("Система не выявила подтверждённых причин отклонения.")
                : context.ruleReasons();
        List<RiskRecommendation> actions = context.delayWorkingDays() > 0
                ? List.of(new RiskRecommendation(
                        "Проверить критические блокировки",
                        "Сверить ожидаемые даты обеспечения и доступность исполнителей.",
                        "FOREMAN",
                        1
                ))
                : List.of(new RiskRecommendation(
                        "Продолжить контроль факта",
                        "Добавьте следующий сменный отчёт для уточнения прогноза.",
                        "BRIGADIER",
                        1
                ));
        return new RiskInsight(
                "Числовой прогноз рассчитан системой по плану, отчётам и зависимостям. "
                        + "AI-объяснение временно недоступно; показана резервная рекомендация.",
                causes,
                actions,
                "RULES_FALLBACK",
                Instant.now(clock)
        );
    }
}
