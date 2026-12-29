package com.timecontour.tasks.internal.controller;

import com.timecontour.tasks.internal.service.TaskQuery;
import com.timecontour.tasks.internal.dto.TaskView.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskReadController {
    private final TaskQuery service;

    @GetMapping
    public Feed list(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @RequestParam(required=false) UUID departmentId,
            @RequestParam(required=false) String status,
            @RequestParam(required=false) String q,
            @RequestParam(required=false) Boolean mine,
            @RequestParam(required=false) Integer page) {
        return service.list(user, id, departmentId, status, q, mine, page);
    }

    @GetMapping("/{task}")
    public Detail detail(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task) {
        return service.detail(user, id, task);
    }

    @GetMapping("/{task}/comments")
    public List<Note> comments(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @RequestParam(required=false) Integer page) {
        return service.comments(user, id, task, page);
    }
}
