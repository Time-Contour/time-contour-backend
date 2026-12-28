package com.timecontour.notifications.internal.application;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.api.NotificationCommands;
import com.timecontour.notifications.internal.application.port.out.NotificationStore;
import com.timecontour.notifications.internal.domain.UserNotification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationApplicationService implements NotificationCommands {
    private final NotificationStore notificationStore;

    public NotificationApplicationService(NotificationStore notificationStore) {
        this.notificationStore = notificationStore;
    }

    public List<NotificationView> listForUser(UUID userId) {
        return notificationStore.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        UserNotification notification = notificationStore.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException());
        notification.markRead();
        notificationStore.save(notification);
    }

    @Override
    @Transactional
    public void notifyUser(UUID userId, String message, String kind) {
        if (userId == null || message == null || message.isBlank()) return;
        notificationStore.save(new UserNotification(userId, message.strip(), kind));
    }

    private NotificationView toView(UserNotification notification) {
        return new NotificationView(notification.getId(), notification.getMessage(),
                notification.getCreatedAt(), notification.isRead(), notification.getKind());
    }
}