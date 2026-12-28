package com.timecontour.ai.internal.risk;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.RiskInsight;

public interface RiskExplanationProvider {

    default boolean usesModel() {
        return true;
    }

    RiskInsight explain(RiskContext context);
}
