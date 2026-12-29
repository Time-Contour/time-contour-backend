package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.mapper.NotificationMapper;
import com.timecontour.notifications.internal.repository.NotificationRepository;
import com.timecontour.notifications.internal.entity.UserNotification;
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
                .map(NotificationMapper::toView)
                .toList();
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        UserNotification notification = notificationStore.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException());
        notification.markRead();
    }
}
