package com.timecontour.reports.internal.dto;

import com.timecontour.shared.AiAnalysisStatus;

import java.time.*;
import java.util.UUID;

public record ShiftReportView(UUID id, UUID authorMemberId, String authorName, LocalDate reportDate,
                              String description, Instant createdAt, Instant updatedAt, AiAnalysisStatus aiStatus,
                              Instant aiAnalyzedAt, long version, boolean editable) {
}
