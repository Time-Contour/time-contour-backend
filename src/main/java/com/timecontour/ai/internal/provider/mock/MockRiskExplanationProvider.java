package com.timecontour.ai.internal.provider.mock;

import com.timecontour.ai.api.RiskAnalysis.*;
import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.internal.service.risk.RiskExplanationProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
@Profile("local")
class MockRiskExplanationProvider implements RiskExplanationProvider {
    public String name() { return "LOCAL_MOCK"; }

    public Result explain(RiskContext context) {
        var findings=new ArrayList<Finding>();
        for (var task:context.tasks()) {
            if (Set.of("COMPLETED","ACCEPTED").contains(task.status())) continue;
            boolean blocked="BLOCKED".equals(task.status());
            boolean late=task.forecast()!=null && task.forecast().isAfter(task.end()) || task.end().isBefore(context.today());
            if (!blocked && !late) continue;
            var affected=new ArrayList<UUID>();
            affected.add(task.id());
            context.tasks().stream().filter(t -> task.related().contains(t.id()))
                    .filter(t -> !Set.of("COMPLETED","ACCEPTED").contains(t.status()))
                    .map(RiskContext.Fact::id).forEach(affected::add);
            findings.add(new Finding(blocked?"SUPPLY":"SCHEDULE",List.of(task.id()),affected,"HIGH",
                    "Возможная задержка · "+task.code(),
                    "LOCAL_MOCK · Срок задачи под угрозой. Влияние на связанные задачи предположительное.",
                    List.of(blocked?"Задача заблокирована":"Прогноз или текущая дата позже плана"),
                    "Есть риск переноса связанных работ.",
                    List.of(new Recommendation("Уточнить срок готовности","PROJECT_MANAGER"))));
        }
        return new Result(findings);
    }
}
