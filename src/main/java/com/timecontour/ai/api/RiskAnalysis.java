package com.timecontour.ai.api;

import java.util.UUID;

public interface RiskAnalysis {
    RiskInsight explain(UUID userId, RiskContext context);
}
