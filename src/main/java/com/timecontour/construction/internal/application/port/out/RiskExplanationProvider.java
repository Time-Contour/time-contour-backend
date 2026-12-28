package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;

public interface RiskExplanationProvider {

    RiskInsight explain(RiskContext context);
}
