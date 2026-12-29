package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.api.dto.TaskNoteSnapshot;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public final class TaskSnapshotMapper {
    private TaskSnapshotMapper() {
    }

    /**
     * Копирует данные задачи без сохранения изменяемых коллекций слоя хранения.
     */
    public static TaskSnapshot toSnapshot(Task task, Map<LocalDate, BigDecimal> dailyOutput,
                                          List<TaskComment> comments, SortedSet<UUID> neighbors) {
        List<TaskNoteSnapshot> notes = comments.stream().map(TaskSnapshotMapper::toNote).toList();
        return new TaskSnapshot(
            task.getId(), task.getCode(), task.getTitle(), task.getDescription(),
            task.getDepartmentId(), task.getAssigneeMemberId(), task.getStatus(),
            task.getPlannedStart(), task.getPlannedEnd(), task.getExpectedCompletionDate(),
            task.getActualEnd(), task.getBlockedReason(), task.getReviewComment(), task.getProgress(),
            task.getPlannedVolume(), task.getCompletedVolume(), task.getUnit(),
            Map.copyOf(dailyOutput), notes, List.copyOf(neighbors), task.getUpdatedAt());
    }

    /**
     * Копирует исходный комментарий и необязательные данные сменного отчёта.
     */
    private static TaskNoteSnapshot toNote(TaskComment comment) {
        return new TaskNoteSnapshot(comment.getCreatedAt(), comment.getText(), comment.getReportDate(),
            comment.getCompletedVolumeDelta(), comment.getWorkerCount(), comment.getDowntimeHours(),
            comment.getDowntimeReason());
    }
}
