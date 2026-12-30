package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.api.dto.TaskNoteSnapshot;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;

import java.util.*;

public final class TaskSnapshotMapper {
    /**
     * Запрещает создание экземпляра статического маппера снимков задач.
     */
    private TaskSnapshotMapper() {
    }

    /**
     * Копирует данные задачи без сохранения изменяемых коллекций слоя хранения.
     */
    public static TaskSnapshot toSnapshot(Task task, List<TaskComment> comments, SortedSet<UUID> neighbors) {
        List<TaskNoteSnapshot> notes = comments.stream().map(TaskSnapshotMapper::toNote).toList();
        return new TaskSnapshot(task.getId(), task.getCode(), task.getTitle(), task.getDescription(),
            task.getDepartmentId(), task.getAssigneeMemberId(), task.getStatus(), task.getPlannedStart(),
            task.getPlannedEnd(), task.getLocation(), notes, List.copyOf(neighbors), task.getUpdatedAt());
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
