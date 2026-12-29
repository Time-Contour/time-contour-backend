package com.timecontour.notifications.internal.service.impl;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.entity.UserNotification;
import com.timecontour.notifications.internal.mapper.NotificationMapper;
import com.timecontour.notifications.internal.repository.NotificationRepository;
import com.timecontour.notifications.internal.service.NotificationApplicationService;
import com.timecontour.notifications.internal.service.NotificationNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationApplicationServiceImpl implements NotificationApplicationService {
    private final NotificationRepository notificationRepository;

    public NotificationApplicationServiceImpl(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Возвращает последние уведомления пользователя.
     */
    public List<NotificationView> listForUser(UUID userId) {
        return notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(NotificationMapper::toView)
            .toList();
    }

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        UserNotification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
            .orElseThrow(() -> new NotificationNotFoundException());
        notification.markRead();
    }
}
