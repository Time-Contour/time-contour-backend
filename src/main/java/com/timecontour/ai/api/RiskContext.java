package com.timecontour.ai.api;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;

public record RiskContext(String revision,LocalDate today,List<Fact> tasks) {
    public record Fact(UUID id,String code,String title,String description,String department,String kind,
                       String status,LocalDate start,LocalDate end,LocalDate expected,LocalDate forecast,
                       BigDecimal progress,String blocked,String review,List<UUID> related,
                       Volume volume,List<String> comments) {}
    public record Volume(BigDecimal plan,BigDecimal done,String unit,BigDecimal remaining,
                         BigDecimal daily,BigDecimal required,LocalDate lastReport, List<BigDecimal> dailyTrend) {}
}
