package com.timecontour.construction.internal.works.dto;

import com.timecontour.construction.internal.risks.domain.RiskLevel;
import com.timecontour.construction.internal.works.domain.WorkStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record WorkView(
        UUID id,
        String code,
        String title,
        String location,
        String unit,
        BigDecimal plannedVolume,
        BigDecimal completedVolume,
        int progressPercent,
        LocalDate planStartDate,
        LocalDate planEndDate,
        LocalDate forecastEndDate,
        long delayWorkingDays,
        BigDecimal averageDailyOutput,
        BigDecimal requiredDailyOutput,
        WorkStatus status,
        RiskLevel riskLevel,
        String readiness,
        String crewName,
        boolean crewConflict,
        List<String> riskReasons
) {
}
