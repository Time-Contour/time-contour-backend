package com.timecontour.construction.internal.risks.dto;

import com.timecontour.construction.internal.works.dto.WorkView;
import java.time.Instant;
import java.util.List;

public record RiskAnalysisView(
        WorkView work,
        String summary,
        List<String> causes,
        List<RecommendedAction> recommendedActions,
        String source,
        Instant analyzedAt
) {
}
