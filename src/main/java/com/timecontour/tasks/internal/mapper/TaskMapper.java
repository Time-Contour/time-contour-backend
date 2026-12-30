package com.timecontour.tasks.internal.mapper;

import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskView;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import java.util.Set;
import org.mapstruct.Mapping;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface TaskMapper {
    /**
     * Формирует DTO задачи вместе со списком разрешённых действий.
     */
    @Mapping(target = "actions", source = "actions")
    TaskView of(Task task, Set<String> actions);

    /**
     * Преобразует сохранённый комментарий задачи в DTO.
     */
    TaskCommentView of(TaskComment comment);
}
