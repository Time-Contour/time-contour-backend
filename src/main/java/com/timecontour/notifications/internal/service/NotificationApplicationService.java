package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.api.NotificationView;
import java.util.List;
import java.util.UUID;

public interface NotificationApplicationService {
    /**
     * Returns the latest notifications owned by the user.
     */
    List<NotificationView> listForUser(UUID userId);

    /**
     * Marks a notification as read after verifying ownership.
     */
    void markRead(UUID userId, UUID notificationId);
}
