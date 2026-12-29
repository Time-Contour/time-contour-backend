package com.timecontour.notifications.internal.application;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.persistence.NotificationRepository;
import com.timecontour.notifications.internal.domain.UserNotification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationApplicationService {
    private final NotificationRepository notificationStore;

    public NotificationApplicationService(NotificationRepository notificationStore) {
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

    private NotificationView toView(UserNotification notification) {
        return new NotificationView(notification.getId(), notification.getMessage(),
                notification.getCreatedAt(), notification.isRead(), notification.getKind());
    }
}