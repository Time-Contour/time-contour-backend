package com.timecontour.tasks.internal.controller;

import com.timecontour.tasks.internal.service.TaskService;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskInput.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @Valid @RequestBody TaskInput input) {
        return service.create(user, id, input);
    }

    @PutMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody TaskInput input) {
        service.update(user, id, task, input);
    }

    @DeleteMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task) {
        service.delete(user, id, task);
    }

    @PutMapping("/{task}/assignee")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody Assign input) {
        service.assign(user, id, task, input);
    }

    @PostMapping("/{task}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID comment(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody Comment input) {
        return service.comment(user, id, task, input);
    }

    @PostMapping("/{task}/relations")
    @ResponseStatus(HttpStatus.CREATED)
    public void link(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody Relation input) {
        service.link(user, id, task, input);
    }

    @DeleteMapping("/{task}/relations/{other}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @PathVariable UUID other) {
        service.unlink(user, id, task, other);
    }

    @PostMapping("/{task}/accept")
    @ResponseStatus(HttpStatus.CREATED)
    public void accept(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task) {
        service.accept(user, id, task);
    }

    @PostMapping("/{task}/return")
    @ResponseStatus(HttpStatus.CREATED)
    public void revise(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody Review input) {
        service.revise(user, id, task, input);
    }

    @PostMapping("/{task}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public void submit(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task) {
        service.submit(user, id, task);
    }

    @PatchMapping("/{task}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void status(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @Valid @RequestBody StatusChange input) {
        service.status(user, id, task, input);
    }
}
