package com.timecontour.ai.internal.risk;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.RiskContext;

public interface RiskExplanationProvider {
    RiskAnalysis.Result explain(RiskContext context);
    String name();
}
