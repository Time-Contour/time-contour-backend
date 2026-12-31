package com.timecontour.tasks.internal.service;

import com.timecontour.shared.PageResult;
import com.timecontour.projects.api.Team;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.dto.TaskStatusTotals;
import com.timecontour.tasks.internal.entity.Task;

import java.util.UUID;

import org.springframework.data.domain.*;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public interface TaskQuery {
    /**
     * Возвращает страницу доступных задач проекта с фильтрацией по отделу, статусу, поиску и исполнителю.
     */
    TaskFeed list(UUID user, UUID id, UUID departmentId, String status, String q, Boolean mine, Integer page);

    /** Возвращает агрегаты всех задач, доступных участнику. */
    TaskStatusTotals summary(UUID userId, UUID projectId);

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    TaskDetail detail(UUID user, UUID id, UUID task);

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    PageResult<TaskCommentView> comments(UUID user, UUID id, UUID task, Integer page);

    /**
     * Загружает задачу указанного проекта и проверяет право на чтение.
     */
    Task readable(Team team, UUID taskId);
}
