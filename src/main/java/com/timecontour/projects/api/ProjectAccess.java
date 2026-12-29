package com.timecontour.projects.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProjectAccess {
    /**
     * Loads project context after checking read access.
     */
    Team read(UUID project, UUID user);

    /**
     * Loads the project under a database lock after checking access.
     */
    Team write(UUID project, UUID user);

    /**
     * Acquires the project database lock inside the current transaction.
     */
    void lock(UUID id);

    /**
     * Returns the configured project time zone.
     */
    String timezone(UUID project);

    /**
     * Loads a consistent snapshot for the project or task group.
     */
    Team snapshot(UUID project);

    /**
     * Checks membership in the selected project.
     */
    boolean participant(UUID project, UUID user);

    /**
     * Returns the identifiers of projects eligible for background processing.
     */
    List<UUID> projectIds();

    /**
     * Atomically reserves quota or rejects the operation when the daily limit is reached.
     */
    boolean reserve(UUID project, Instant now);
}
