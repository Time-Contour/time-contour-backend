package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.internal.dto.NotificationFeed;

import java.util.Set;
import java.util.UUID;
import com.timecontour.notifications.internal.dto.NotificationUnreadView;

public interface NotificationApplicationService {
    /**
     * Возвращает последние уведомления пользователя.
     */
    NotificationFeed listForUser(UUID userId, Integer page);

    /** Помечает пакет видимых уведомлений и возвращает остаток непрочитанных. */
    NotificationUnreadView markSeen(UUID userId, Set<UUID> ids);

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    void markRead(UUID userId, UUID notificationId);
}
