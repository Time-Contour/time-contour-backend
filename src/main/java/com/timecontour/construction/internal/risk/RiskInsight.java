package com.timecontour.construction.internal.risk;

import java.time.Instant;
import java.util.List;

public record RiskInsight(
        String summary,
        List<String> causes,
        List<RiskRecommendation> recommendedActions,
        String source,
        Instant analyzedAt
) {

    public RiskInsight {
        causes = List.copyOf(causes);
        recommendedActions = List.copyOf(recommendedActions);
    }
}
