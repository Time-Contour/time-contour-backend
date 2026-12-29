package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.internal.entity.*;
import com.timecontour.tasks.internal.dto.TaskView;
import com.timecontour.tasks.internal.dto.TaskView.Note;
import java.util.Set;

public final class TaskMapper {
    private TaskMapper() {}

    public static TaskView of(Task t,Set<String> actions) {
        return new TaskView(t.getId(),t.getCode(),t.getTitle(),t.getDescription(),t.getDepartmentId(),
                t.getAssigneeMemberId(),t.getStatus(),t.getPlannedStart(),t.getPlannedEnd(),t.getExpectedCompletionDate(),
                t.getProgress(),t.getBlockedReason(),t.getVersion(),t.getPlannedVolume(),t.getCompletedVolume(),
                t.getUnit(),t.getLocation(),t.getReviewComment(),t.getAiStatus(),t.getAiAnalyzedAt(),actions);
    }

    public static Note of(TaskComment c) {
        return new Note(c.getId(),c.getAuthorUserId(),c.getText(),c.getCreatedAt(),c.getReportDate(),
                c.getCompletedVolumeDelta(),c.getWorkerCount(),c.getDowntimeHours(),c.getDowntimeReason());
    }
}
