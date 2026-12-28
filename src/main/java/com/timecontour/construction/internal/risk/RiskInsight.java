package com.timecontour.construction.internal.risk;

import com.timecontour.construction.internal.dto.ConstructionDtos.RecommendedAction;

import java.time.Instant;
import java.util.List;

public record RiskInsight(String summary, List<String> causes,
                          List<RecommendedAction> recommendedActions,
                          String source, Instant analyzedAt) {}
