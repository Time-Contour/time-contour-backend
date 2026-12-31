package com.timecontour.tasks.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.shared.PageResult;
import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.dto.TaskStatusTotals;
import com.timecontour.tasks.internal.service.TaskQuery;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Задачи")
@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskReadController {
    private final TaskQuery taskQuery;

    /**
     * Возвращает страницу доступных задач проекта с фильтрацией по отделу, статусу, поиску и исполнителю.
     */
    @Operation(summary = "Возвращает страницу доступных задач проекта с фильтрацией по отделу, статусу, поиску и исполнителю")
    @GetMapping
    public TaskFeed list(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                         @PathVariable UUID id,
                         @RequestParam(required = false) UUID departmentId,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) Boolean mine,
                         @RequestParam(required = false) Integer page) {
        return taskQuery.list(user, id, departmentId, status, q, mine, page);
    }

    /** Возвращает количество доступных задач по статусам для обзора. */
    @Operation(summary = "Возвращает количество доступных задач по статусам для обзора")
    @GetMapping("/summary")
    public TaskStatusTotals summary(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        return taskQuery.summary(userId, id);
    }

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    @Operation(summary = "Возвращает запрошенную задачу, доступные связи и возможных исполнителей")
    @GetMapping("/{task}")
    public TaskDetail detail(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                             @PathVariable UUID id,
                             @PathVariable UUID task) {
        return taskQuery.detail(user, id, task);
    }

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    @Operation(summary = "Возвращает страницу комментариев задачи, доступной пользователю для чтения")
    @GetMapping("/{task}/comments")
    public PageResult<TaskCommentView> comments(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                                @PathVariable UUID id,
                                                @PathVariable UUID task,
                                                @RequestParam(required = false) Integer page) {
        return taskQuery.comments(user, id, task, page);
    }
}
