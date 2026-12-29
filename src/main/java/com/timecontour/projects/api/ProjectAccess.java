package com.timecontour.projects.api;

import java.util.*;
import java.time.Instant;

public interface ProjectAccess {
    Team read(UUID project, UUID user);
    Team write(UUID project, UUID user);
    void lock(UUID id);
    String timezone(UUID project);
    Team snapshot(UUID project);
    boolean participant(UUID project, UUID user);
    List<UUID> projectIds();
    boolean reserve(UUID project, Instant now);
}
