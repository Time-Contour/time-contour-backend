package com.timecontour.ai.internal.service.risk;

import com.timecontour.ai.api.*;
import com.timecontour.ai.internal.NetworkGuard;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class RiskAnalysisService implements RiskAnalysis {
    private final RiskExplanationProvider provider;
    private final ObjectMapper json;
    public String provider() { return provider.name(); }

    @Transactional(propagation=Propagation.NEVER)
    public Result analyze(RiskContext context) {
        NetworkGuard.check();
        var result=provider.explain(context);
        RiskSchema.validate(json.writeValueAsString(result));
        var ids=context.tasks().stream().map(RiskContext.Fact::id).toList();
        for (var risk:result.risks()) {
            if (!ids.containsAll(risk.causeTaskIds()) || !ids.containsAll(risk.affectedTaskIds())) {
                throw new IllegalStateException("Неизвестная задача в ответе");
            }
        }
        return result;
    }
}
