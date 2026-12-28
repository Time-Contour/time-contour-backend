package com.timecontour.construction.internal.risk;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record RiskContext(String workCode, String workTitle, String riskLevel,
                          LocalDate plannedEndDate, LocalDate forecastEndDate, long delayWorkingDays,
                          BigDecimal remainingVolume, String unit, BigDecimal averageDailyOutput,
                          BigDecimal requiredDailyOutput, List<String> ruleReasons,
                          List<String> recentStopReasons, List<String> dependentWorks) {

    public RiskContext {
        ruleReasons = List.copyOf(ruleReasons);
        recentStopReasons = List.copyOf(recentStopReasons);
        dependentWorks = List.copyOf(dependentWorks);
    }
}
