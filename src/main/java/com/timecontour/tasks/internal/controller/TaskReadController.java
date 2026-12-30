package com.timecontour.tasks.internal.controller;

import com.timecontour.shared.PageResult;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.service.TaskQuery;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskReadController {
    private final TaskQuery taskQuery;

    /**
     * Возвращает страницу доступных задач проекта с фильтрацией по отделу, статусу, поиску и исполнителю.
     */
    @GetMapping
    public TaskFeed list(@AuthenticationPrincipal UUID user,
                         @PathVariable UUID id,
                         @RequestParam(required = false) UUID departmentId,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) Boolean mine,
                         @RequestParam(required = false) Integer page) {
        return taskQuery.list(user, id, departmentId, status, q, mine, page);
    }

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    @GetMapping("/{task}")
    public TaskDetail detail(@AuthenticationPrincipal UUID user,
                             @PathVariable UUID id,
                             @PathVariable UUID task) {
        return taskQuery.detail(user, id, task);
    }

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    @GetMapping("/{task}/comments")
    public PageResult<TaskCommentView> comments(@AuthenticationPrincipal UUID user,
                                                @PathVariable UUID id,
                                                @PathVariable UUID task,
                                                @RequestParam(required = false) Integer page) {
        return taskQuery.comments(user, id, task, page);
    }
}
