package com.timecontour.construction.internal.risk;

public interface RiskExplanationProvider {
    RiskInsight explain(RiskContext context);
}
