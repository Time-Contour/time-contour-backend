package com.timecontour.risks.internal.dto;

import com.timecontour.risks.internal.domain.AiRisk;
import com.timecontour.ai.api.RiskAnalysis.Recommendation;
import com.timecontour.tasks.api.TaskFacade;
import java.time.Instant;
import java.util.*;
import jakarta.validation.constraints.NotNull;

public record RiskView(UUID id,UUID taskId,String category,AiRisk.Severity severity,String title,
                       String description,List<String> evidence,String potentialConsequences,
                       List<Recommendation> recommendations,AiRisk.Related relatedTasks,AiRisk.Status status,
                       boolean current,Instant lastDetectedAt) {
    public record Feed(List<RiskView> items,long total,List<TaskFacade.Link> links,TaskFacade.Summary analysis,
                       boolean manage,String provider) {}
    public record Change(@NotNull AiRisk.Status status) {}

    public static RiskView of(AiRisk r) {
        return new RiskView(r.getId(),r.getTaskId(),r.getCategory(),r.getSeverity(),r.getTitle(),r.getDescription(),
                r.getEvidence(),r.getPotentialConsequences(),r.getRecommendations(),r.getRelatedTasks(),r.getStatus(),
                r.isCurrent(),r.getLastDetectedAt());
    }
}
