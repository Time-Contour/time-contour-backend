package com.timecontour.risks.internal.dto;

import com.timecontour.ai.api.dto.RiskRecommendation;
import com.timecontour.risks.internal.entity.AiRisk;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskView(UUID id, UUID taskId, String category, AiRisk.Severity severity, String title,
                       String description, List<String> evidence, String potentialConsequences,
                       List<RiskRecommendation> recommendations, AiRisk.Related relatedTasks, AiRisk.Status status,
                       boolean current, Instant lastDetectedAt, long version) {

}
