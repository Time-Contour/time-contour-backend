package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.api.dto.TaskNoteSnapshot;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import java.util.List;
import java.util.SortedSet;
import java.util.UUID;
import org.mapstruct.Mapping;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface TaskSnapshotMapper {
    /**
     * Формирует снимок задачи для AI, включая комментарии и связи.
     */
    @Mapping(target = "comments", source = "comments")
    @Mapping(target = "relatedTaskIds", source = "neighbors")
    TaskSnapshot toSnapshot(Task task, List<TaskComment> comments, SortedSet<UUID> neighbors);

    /**
     * Преобразует комментарий в снимок.
     */
    @Mapping(target = "at", source = "createdAt")
    TaskNoteSnapshot toNote(TaskComment comment);
}
