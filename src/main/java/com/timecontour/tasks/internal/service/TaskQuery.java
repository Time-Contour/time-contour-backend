package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.Team;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.entity.Task;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.*;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public interface TaskQuery {
    /**
     * Returns the resources visible to the requesting user.
     */
    TaskFeed list(UUID user, UUID id, UUID departmentId, String status, String q, Boolean mine, Integer page);

    /**
     * Returns the requested task and its accessible relations and assignee options.
     */
    TaskDetail detail(UUID user, UUID id, UUID task);

    /**
     * Returns a page of comments for a task the actor can read.
     */
    List<TaskCommentView> comments(UUID user, UUID id, UUID task, Integer page);

    /**
     * Loads the task in its project and verifies read permission.
     */
    Task readable(Team t, UUID task);
}
