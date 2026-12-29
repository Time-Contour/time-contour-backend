package com.timecontour.risks.internal.mapper;

import com.timecontour.risks.internal.dto.RiskView;
import com.timecontour.risks.internal.entity.AiRisk;

public final class RiskMapper {
    private RiskMapper() {
    }

    /**
     * Maps the supplied domain values into the corresponding response.
     */
    public static RiskView of(AiRisk r) {
        return new RiskView(r.getId(), r.getTaskId(), r.getCategory(), r.getSeverity(), r.getTitle(), r.getDescription(),
            r.getEvidence(), r.getPotentialConsequences(), r.getRecommendations(), r.getRelatedTasks(), r.getStatus(),
            r.isCurrent(), r.getLastDetectedAt());
    }
}
