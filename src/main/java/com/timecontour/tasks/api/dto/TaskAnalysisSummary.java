package com.timecontour.tasks.api.dto;

import java.time.Instant;
import java.util.Map;

public record TaskAnalysisSummary(Instant analyzedAt, Map<String, Long> states, long overdue, long blocked) {
}
