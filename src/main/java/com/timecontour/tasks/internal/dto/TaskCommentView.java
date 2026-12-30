package com.timecontour.tasks.internal.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskCommentView(UUID id, UUID authorUserId, String text, Instant createdAt, LocalDate reportDate,
                              BigDecimal completedVolumeDelta, Integer workerCount, BigDecimal downtimeHours,
                              String downtimeReason) {
}
