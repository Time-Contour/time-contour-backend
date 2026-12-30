package com.timecontour.notifications.api;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(UUID id, String message, Instant createdAt, boolean read, String kind) {
}
