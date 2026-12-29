package com.timecontour.tasks.internal.controller;

import com.timecontour.tasks.internal.dto.TaskAssignmentRequest;
import com.timecontour.tasks.internal.dto.TaskCommentRequest;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;
import com.timecontour.tasks.internal.dto.TaskReviewRequest;
import com.timecontour.tasks.internal.dto.TaskStatusRequest;
import com.timecontour.tasks.internal.service.TaskService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects/{id}/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService service;

    /**
     * Creates the requested resource after validating its input and permissions.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @Valid @RequestBody TaskInput input) {
        return service.create(user, id, input);
    }

    /**
     * Applies the validated update with authorization and version checks.
     */
    @PutMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskInput input) {
        service.update(user, id, task, input);
    }

    /**
     * Removes a resource after checking permissions and dependent data.
     */
    @DeleteMapping("/{task}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.delete(user, id, task);
    }

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    @PutMapping("/{task}/assignee")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskAssignmentRequest input) {
        service.assign(user, id, task, input);
    }

    /**
     * Records an idempotent task comment and any valid shift progress.
     */
    @PostMapping("/{task}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID comment(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @PathVariable UUID task,
                        @Valid @RequestBody TaskCommentRequest input) {
        return service.comment(user, id, task, input);
    }

    /**
     * Creates a validated relationship between two tasks.
     */
    @PostMapping("/{task}/relations")
    @ResponseStatus(HttpStatus.CREATED)
    public void link(@AuthenticationPrincipal UUID user,
                     @PathVariable UUID id,
                     @PathVariable UUID task,
                     @Valid @RequestBody TaskRelationRequest input) {
        service.link(user, id, task, input);
    }

    /**
     * Removes the specified task relationship.
     */
    @DeleteMapping("/{task}/relations/{other}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @PathVariable UUID other) {
        service.unlink(user, id, task, other);
    }

    /**
     * Accepts completed construction work after checking the review permissions.
     */
    @PostMapping("/{task}/accept")
    @ResponseStatus(HttpStatus.CREATED)
    public void accept(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.accept(user, id, task);
    }

    /**
     * Returns work for correction with the review comment.
     */
    @PostMapping("/{task}/return")
    @ResponseStatus(HttpStatus.CREATED)
    public void revise(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskReviewRequest input) {
        service.revise(user, id, task, input);
    }

    /**
     * Submits completed work for review.
     */
    @PostMapping("/{task}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public void submit(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task) {
        service.submit(user, id, task);
    }

    /**
     * Validates and applies the requested status transition.
     */
    @PatchMapping("/{task}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void status(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID task,
                       @Valid @RequestBody TaskStatusRequest input) {
        service.status(user, id, task, input);
    }
}
