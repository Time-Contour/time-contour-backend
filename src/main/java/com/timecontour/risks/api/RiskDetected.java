package com.timecontour.risks.api;

import java.time.Instant;
import java.util.UUID;

public record RiskDetected(UUID eventId, UUID projectId, UUID resourceId, UUID userId, Instant occurredAt) {
}
