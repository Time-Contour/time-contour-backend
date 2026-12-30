package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.internal.dto.NotificationFeed;

import java.util.UUID;

public interface NotificationApplicationService {
    /**
     * Возвращает последние уведомления пользователя.
     */
    NotificationFeed listForUser(UUID userId, Integer page);

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    void markRead(UUID userId, UUID notificationId);
}
