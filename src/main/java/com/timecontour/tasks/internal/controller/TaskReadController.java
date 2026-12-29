package com.timecontour.tasks.internal.controller;

import com.timecontour.tasks.internal.dto.TaskCommentView;
import com.timecontour.tasks.internal.dto.TaskDetail;
import com.timecontour.tasks.internal.dto.TaskFeed;
import com.timecontour.tasks.internal.service.TaskQuery;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskReadController {
    private final TaskQuery service;

    /**
     * Возвращает ресурсы, доступные текущему пользователю.
     */
    @GetMapping
    public TaskFeed list(@AuthenticationPrincipal UUID user,
                         @PathVariable UUID id,
                         @RequestParam(required = false) UUID departmentId,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) Boolean mine,
                         @RequestParam(required = false) Integer page) {
        return service.list(user, id, departmentId, status, q, mine, page);
    }

    /**
     * Возвращает запрошенную задачу, доступные связи и возможных исполнителей.
     */
    @GetMapping("/{task}")
    public TaskDetail detail(@AuthenticationPrincipal UUID user,
                             @PathVariable UUID id,
                             @PathVariable UUID task) {
        return service.detail(user, id, task);
    }

    /**
     * Возвращает страницу комментариев задачи, доступной пользователю для чтения.
     */
    @GetMapping("/{task}/comments")
    public List<TaskCommentView> comments(@AuthenticationPrincipal UUID user,
                                          @PathVariable UUID id,
                                          @PathVariable UUID task,
                                          @RequestParam(required = false) Integer page) {
        return service.comments(user, id, task, page);
    }
}
