package com.timecontour.tasks.internal.dto;

import com.timecontour.tasks.internal.entity.TaskStatus;

import com.timecontour.shared.AiAnalysisStatus;

import java.time.*;
import java.util.Set;
import java.util.UUID;

public record TaskView(UUID id, String code, String title, String description, UUID departmentId,
                       UUID assigneeMemberId, TaskStatus status, LocalDate plannedStart, LocalDate plannedEnd,
                       long version, String location, AiAnalysisStatus aiStatus, Instant aiAnalyzedAt,
                       Set<String> actions) {
}
