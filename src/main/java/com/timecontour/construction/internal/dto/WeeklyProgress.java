package com.timecontour.construction.internal.dto;

import java.math.BigDecimal;

public record WeeklyProgress(String week, BigDecimal completedVolume) {
}
