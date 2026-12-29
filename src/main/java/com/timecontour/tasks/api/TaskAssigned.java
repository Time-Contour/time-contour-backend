package com.timecontour.tasks.api;

import java.time.Instant;
import java.util.UUID;

public record TaskAssigned(UUID eventId, UUID projectId, UUID resourceId, UUID userId, Instant occurredAt) {
}
