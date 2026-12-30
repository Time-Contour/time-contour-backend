package com.timecontour.risks.internal.mapper;

import com.timecontour.risks.internal.dto.RiskView;
import com.timecontour.risks.internal.entity.AiRisk;

public final class RiskMapper {
    /**
     * Запрещает создание экземпляра статического маппера рисков.
     */
    private RiskMapper() {
    }

    /**
     * Преобразует сущность риска в DTO с причиной, последствиями, рекомендациями и связанными задачами.
     */
    public static RiskView of(AiRisk r) {
        return new RiskView(r.getId(), r.getTaskId(), r.getCategory(), r.getSeverity(), r.getTitle(), r.getDescription(),
            r.getEvidence(), r.getPotentialConsequences(), r.getRecommendations(), r.getRelatedTasks(), r.getStatus(),
            r.isCurrent(), r.getLastDetectedAt());
    }
}
