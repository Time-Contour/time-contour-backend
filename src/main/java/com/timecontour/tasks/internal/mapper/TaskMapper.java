package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskView;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import java.util.Set;

public final class TaskMapper {
    private TaskMapper() {
    }

    /**
     * Преобразует доменные данные в соответствующий DTO ответа.
     */
    public static TaskView of(Task task, Set<String> actions) {
        return new TaskView(task.getId(), task.getCode(), task.getTitle(), task.getDescription(), task.getDepartmentId(),
            task.getAssigneeMemberId(), task.getStatus(), task.getPlannedStart(), task.getPlannedEnd(),
            task.getVersion(), task.getLocation(), task.getAiStatus(), task.getAiAnalyzedAt(), actions);
    }

    /**
     * Преобразует доменные данные в соответствующий DTO ответа.
     */
    public static TaskCommentView of(TaskComment c) {
        return new TaskCommentView(c.getId(), c.getAuthorUserId(), c.getText(), c.getCreatedAt(), c.getReportDate(),
            c.getCompletedVolumeDelta(), c.getWorkerCount(), c.getDowntimeHours(), c.getDowntimeReason());
    }
}
