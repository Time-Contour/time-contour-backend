package com.timecontour.risks.internal.mapper;

import com.timecontour.risks.internal.entity.*;
import com.timecontour.risks.internal.dto.RiskView;

public final class RiskMapper {
    private RiskMapper() {}

    public static RiskView of(AiRisk r) {
        return new RiskView(r.getId(),r.getTaskId(),r.getCategory(),r.getSeverity(),r.getTitle(),r.getDescription(),
                r.getEvidence(),r.getPotentialConsequences(),r.getRecommendations(),r.getRelatedTasks(),r.getStatus(),
                r.isCurrent(),r.getLastDetectedAt());
    }
}
