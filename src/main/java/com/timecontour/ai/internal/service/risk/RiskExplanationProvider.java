package com.timecontour.ai.internal.service.risk;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;

public interface RiskExplanationProvider {
    /**
     * Generates a structured AI risk result for the task context.
     */
    RiskAnalysisResult explain(RiskContext context);

    /**
     * Returns the configured AI provider identifier.
     */
    String name();
}
