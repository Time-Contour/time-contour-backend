package com.timecontour.construction.internal.projects.dto;

import java.math.BigDecimal;

public record WeeklyProgress(String week, BigDecimal completedVolume) {
}
