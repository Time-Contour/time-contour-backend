package com.timecontour.construction.internal.works.domain;

import com.timecontour.construction.internal.risks.domain.RiskLevel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record Forecast(
        LocalDate forecastEndDate,
        long delayWorkingDays,
        BigDecimal averageDailyOutput,
        BigDecimal requiredDailyOutput,
        RiskLevel riskLevel,
        String readiness,
        List<String> blockers,
        List<String> reasons,
        boolean insufficientData
) {

    public Forecast {
        blockers = List.copyOf(blockers);
        reasons = List.copyOf(reasons);
    }
}
