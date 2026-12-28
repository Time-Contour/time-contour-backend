package com.timecontour.ai.internal.risk;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.RiskInsight;
import com.timecontour.ai.api.RiskRecommendation;
import com.timecontour.ai.internal.quota.GenerationQuota;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskInsightService implements RiskAnalysis {

    private final RiskExplanationProvider provider;
    private final Clock clock;
    private final GenerationQuota quota;

    @Override
    public RiskInsight explain(UUID userId, RiskContext context) {
        var day = provider.usesModel() ? quota.reserve(userId) : null;
        try {
            return provider.explain(context);
        } catch (RuntimeException exception) {
            if (day != null) quota.refund(userId, day);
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
