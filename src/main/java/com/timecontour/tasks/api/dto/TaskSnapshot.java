package com.timecontour.tasks.api.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskSnapshot(UUID id, String code, String title, String description, UUID department, UUID member,
                           String status, LocalDate start, LocalDate end, LocalDate expected, LocalDate actualEnd,
                           String blocked, String review, BigDecimal progress, BigDecimal plan, BigDecimal done,
                           String unit, Map<LocalDate, BigDecimal> output, List<TaskNoteSnapshot> comments,
                           List<UUID> related, Instant updated) {
}
