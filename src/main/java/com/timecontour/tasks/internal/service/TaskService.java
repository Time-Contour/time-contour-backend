package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.tasks.internal.dto.TaskAssignmentRequest;
import com.timecontour.tasks.internal.dto.TaskCommentRequest;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskRelationRequest;
import com.timecontour.tasks.internal.dto.TaskReviewRequest;
import com.timecontour.tasks.internal.dto.TaskStatusRequest;
import java.time.*;
import java.util.UUID;

import static com.timecontour.shared.Checks.*;

public interface TaskService {
    /**
     * Prevents membership changes while dependent tasks are still assigned.
     */
    void checkTransfer(BeforeTransfer event);

    /**
     * Creates the requested resource after validating its input and permissions.
     */
    UUID create(UUID user, UUID id, TaskInput input);

    /**
     * Applies the validated update with authorization and version checks.
     */
    void update(UUID user, UUID id, UUID task, TaskInput input);

    /**
     * Removes a resource after checking permissions and dependent data.
     */
    void delete(UUID user, UUID id, UUID task);

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    void assign(UUID user, UUID id, UUID task, TaskAssignmentRequest input);

    /**
     * Records an idempotent task comment and any valid shift progress.
     */
    UUID comment(UUID user, UUID id, UUID task, TaskCommentRequest input);

    /**
     * Creates a validated relationship between two tasks.
     */
    void link(UUID user, UUID id, UUID task, TaskRelationRequest input);

    /**
     * Removes the specified task relationship.
     */
    void unlink(UUID user, UUID id, UUID task, UUID other);

    /**
     * Validates and applies the requested status transition.
     */
    void status(UUID user, UUID id, UUID task, TaskStatusRequest input);

    /**
     * Submits completed work for review.
     */
    void submit(UUID user, UUID id, UUID task);

    /**
     * Accepts completed construction work after checking the review permissions.
     */
    void accept(UUID user, UUID id, UUID task);

    /**
     * Returns work for correction with the review comment.
     */
    void revise(UUID user, UUID id, UUID task, TaskReviewRequest input);
}
