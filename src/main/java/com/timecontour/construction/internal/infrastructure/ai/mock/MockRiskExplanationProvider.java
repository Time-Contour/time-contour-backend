package com.timecontour.construction.internal.infrastructure.ai.mock;

import com.timecontour.construction.internal.application.port.out.RiskExplanationProvider;
import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;
import com.timecontour.construction.internal.risk.RiskRecommendation;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@Profile({"local", "test"})
public class MockRiskExplanationProvider implements RiskExplanationProvider {

    private final Clock clock;

    public MockRiskExplanationProvider(Clock clock) {
        this.clock = clock;
    }

    @Override
    public RiskInsight explain(RiskContext context) {
        List<String> causes = new ArrayList<>(context.ruleReasons());
        if (!context.recentStopReasons().isEmpty()) {
            causes.add("В сменных отчётах указаны причины простоев: "
                    + String.join("; ", context.recentStopReasons()) + ".");
        }
        if (!context.dependentWorks().isEmpty()) {
            causes.add("От результата работы зависят следующие операции: "
                    + String.join("; ", context.dependentWorks()) + ".");
        }
        if (causes.isEmpty()) {
            causes.add("По текущим данным существенных блокировок не обнаружено.");
        }

        List<RiskRecommendation> actions = context.delayWorkingDays() > 0
                ? List.of(
                        new RiskRecommendation(
                                "Подтвердить дату поставки",
                                "Уточнить наличие материалов и зафиксировать дату готовности.",
                                "DEPARTMENT_MEMBER",
                                1
                        ),
                        new RiskRecommendation(
                                "Проверить состав бригады",
                                "Оценить доступность исполнителей без автоматического изменения графика.",
                                "FOREMAN",
                                2
                        )
                )
                : List.of(new RiskRecommendation(
                        "Обновить сменный отчёт",
                        "Следующий отчёт позволит пересчитать фактический темп.",
                        "BRIGADIER",
                        1
                ));

        return new RiskInsight(
                context.delayWorkingDays() > 0
                        ? "Текущий прогноз указывает на возможное нарушение планового срока. "
                                + "Проверьте причины простоев и готовность обеспечивающих задач."
                        : "По текущим данным работа укладывается в плановый срок. "
                                + "Продолжайте фиксировать фактический объём и простои.",
                causes.stream().limit(5).toList(),
                actions,
                "LOCAL_MOCK",
                Instant.now(clock)
        );
    }
}
