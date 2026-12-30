package com.timecontour.projects.api;

import java.time.Instant;
import java.util.UUID;

public record ProjectMemberAssigned(UUID eventId, UUID projectId, UUID resourceId, UUID userId, Instant occurredAt) {
}
