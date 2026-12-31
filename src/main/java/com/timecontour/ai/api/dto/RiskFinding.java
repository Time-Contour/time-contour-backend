package com.timecontour.ai.api.dto;

import java.util.List;
import java.util.UUID;

public record RiskFinding(List<UUID> causeTaskIds, List<UUID> affectedTaskIds, String severity,
                          String title, String description, List<String> evidence, String potentialConsequences,
                          List<RiskRecommendation> recommendations) {
}
