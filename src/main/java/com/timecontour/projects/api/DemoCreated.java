package com.timecontour.projects.api;

import java.time.LocalDate;
import java.util.UUID;

public record DemoCreated(UUID project, UUID user, UUID site, UUID supply, UUID lead, UUID worker, UUID head,
                          UUID foremanUserId,
                          LocalDate today) {
}
