package com.timecontour.notifications.api;

import java.util.UUID;

public interface NotificationCommands {
    void notifyUser(UUID userId, String message, String kind);
}