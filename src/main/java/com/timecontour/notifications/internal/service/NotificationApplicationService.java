package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.api.NotificationView;
import java.util.List;
import java.util.UUID;

public interface NotificationApplicationService {
    /**
     * Возвращает последние уведомления пользователя.
     */
    List<NotificationView> listForUser(UUID userId);

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    void markRead(UUID userId, UUID notificationId);
}
