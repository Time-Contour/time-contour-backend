package com.timecontour.tasks.api;

import com.timecontour.projects.api.Team;
import com.timecontour.tasks.api.dto.TaskAnalysisSummary;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskLink;
import java.time.*;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TaskFacade {

    /**
     * Returns the eligible candidates subject to the supplied filters.
     */
    List<UUID> candidates(UUID project);

    /**
     * Acquires a bounded analysis lease for a related task group.
     */
    TaskClaim claim(UUID project, UUID anchor);

    /**
     * Checks whether the input changed or the previous analysis has expired.
     */
    boolean needsAnalysis(TaskClaim claim, String hash);

    /**
     * Completes a claimed analysis if the lease and task snapshot remain valid.
     */
    boolean complete(TaskClaim claim, String hash);

    /**
     * Releases the failed analysis claim and records retry state.
     */
    void failed(TaskClaim claim);

    /**
     * Aggregates project task analysis states and overdue and blocked counts.
     */
    TaskAnalysisSummary summary(Team team);

    /**
     * Checks that the requested resource exists in its scope.
     */
    boolean exists(UUID project, UUID task);

    /**
     * Resolves task labels in one lookup and marks which links the actor can open.
     */
    List<TaskLink> links(Team team, Collection<UUID> ids);
}
