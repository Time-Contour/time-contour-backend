package com.timecontour.tasks.internal.dto;

import java.util.*;
import java.time.*;
import java.math.BigDecimal;

public record TaskView(UUID id, String code, String title, String description, UUID departmentId,
        UUID assigneeMemberId, String status, LocalDate plannedStart, LocalDate plannedEnd, LocalDate expectedCompletionDate,
        BigDecimal progress,String blockedReason,long version,BigDecimal plannedVolume,BigDecimal completedVolume,
        String unit,String location,String reviewComment,String aiStatus,Instant aiAnalyzedAt,Set<String> actions) {

    public record Detail(TaskView task,List<TaskView> related,List<UUID> assignees) {}
    public record Feed(List<TaskView> items, long total, List<UUID> creatable) {}
    public record Note(UUID id,UUID authorUserId,String text,Instant createdAt,LocalDate reportDate,
                       BigDecimal completedVolumeDelta,Integer workerCount,BigDecimal downtimeHours,String downtimeReason) {}
}
