package com.timecontour.ai.api;

import com.timecontour.ai.api.dto.RiskAnalysisResult;
import java.util.*;

public interface RiskAnalysis {

    /**
     * Obtains and validates a risk analysis for the supplied task facts.
     */
    RiskAnalysisResult analyze(RiskContext context);

    /**
     * Returns the configured risk-analysis provider.
     */
    String provider();
}
