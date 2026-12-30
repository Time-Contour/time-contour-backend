package com.timecontour.reports.api.dto;

import com.timecontour.tasks.api.dto.TaskSnapshot;
import java.time.*;
import java.util.List;
import java.util.UUID;

/** Неизменяемый снимок отчёта и связанных задач для проверки актуальности результата. */
public record ShiftReportSnapshot(UUID id, UUID authorMemberId, LocalDate reportDate, String description,
                                  Instant updatedAt, List<TaskSnapshot> tasks) {}
