package com.timecontour.tasks.internal.dto;

import java.time.*;
import java.util.Set;
import java.util.UUID;

public record TaskView(UUID id, String code, String title, String description, UUID departmentId,
                       UUID assigneeMemberId, String status, LocalDate plannedStart, LocalDate plannedEnd,
                       long version, String location, String aiStatus, Instant aiAnalyzedAt,
                       Set<String> actions) {
}
