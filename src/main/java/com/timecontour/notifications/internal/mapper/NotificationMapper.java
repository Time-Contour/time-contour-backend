package com.timecontour.notifications.internal.mapper;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.entity.UserNotification;

public final class NotificationMapper {
    /**
     * Запрещает создание экземпляра статического маппера уведомлений.
     */
    private NotificationMapper() {
    }

    /**
     * Преобразует сущность в DTO ответа.
     */
    public static NotificationView toView(UserNotification notification) {
        return new NotificationView(notification.getId(), notification.getMessage(),
            notification.getCreatedAt(), notification.isRead(), notification.getKind());
    }
}
