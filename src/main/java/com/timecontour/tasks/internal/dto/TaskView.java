package com.timecontour.tasks.internal.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskView(UUID id, String code, String title, String description, UUID departmentId,
                       UUID assigneeMemberId, String status, LocalDate plannedStart, LocalDate plannedEnd,
                       LocalDate expectedCompletionDate,
                       BigDecimal progress, String blockedReason, long version, BigDecimal plannedVolume,
                       BigDecimal completedVolume,
                       String unit, String location, String reviewComment, String aiStatus, Instant aiAnalyzedAt,
                       Set<String> actions) {

}
