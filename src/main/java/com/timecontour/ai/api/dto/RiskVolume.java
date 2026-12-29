package com.timecontour.ai.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public record RiskVolume(BigDecimal plan, BigDecimal done, String unit, BigDecimal remaining,
                         BigDecimal daily, BigDecimal required, LocalDate lastReport, List<BigDecimal> dailyTrend) {
}
