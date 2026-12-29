package com.timecontour.tasks.internal.dto;

import com.timecontour.tasks.internal.domain.*;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;

public record TaskView(UUID id, String code, String title, String description, UUID departmentId,
        UUID assigneeMemberId, String status, LocalDate plannedStart, LocalDate plannedEnd, LocalDate expectedCompletionDate,
        BigDecimal progress,String blockedReason,long version,BigDecimal plannedVolume,BigDecimal completedVolume,
        String unit,String location,String reviewComment,String aiStatus,Instant aiAnalyzedAt,Set<String> actions) {
    public static TaskView of(Task t,Set<String> actions) {
        return new TaskView(t.getId(),t.getCode(),t.getTitle(),t.getDescription(),t.getDepartmentId(),
                t.getAssigneeMemberId(),t.getStatus(),t.getPlannedStart(),t.getPlannedEnd(),t.getExpectedCompletionDate(),
                t.getProgress(),t.getBlockedReason(),t.getVersion(),t.getPlannedVolume(),t.getCompletedVolume(),
                t.getUnit(),t.getLocation(),t.getReviewComment(),t.getAiStatus(),t.getAiAnalyzedAt(),actions);
    }
    public record Detail(TaskView task,List<TaskView> related,List<UUID> assignees) {}
    public record Feed(List<TaskView> items, long total, List<UUID> creatable) {}
    public record Note(UUID id,UUID authorUserId,String text,Instant createdAt,LocalDate reportDate,
                       BigDecimal completedVolumeDelta,Integer workerCount,BigDecimal downtimeHours,String downtimeReason) {
        public static Note of(TaskComment c) {
            return new Note(c.getId(),c.getAuthorUserId(),c.getText(),c.getCreatedAt(),c.getReportDate(),
                    c.getCompletedVolumeDelta(),c.getWorkerCount(),c.getDowntimeHours(),c.getDowntimeReason());
        }
    }
}
