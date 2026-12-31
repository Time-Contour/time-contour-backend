package com.timecontour.notifications.internal.service.impl;

import org.springframework.data.domain.Page;
import com.timecontour.shared.Pagination;
import com.timecontour.notifications.internal.dto.NotificationFeed;
import com.timecontour.notifications.internal.entity.UserNotification;
import com.timecontour.notifications.internal.mapper.NotificationMapper;
import com.timecontour.notifications.internal.repository.NotificationRepository;
import com.timecontour.notifications.internal.service.NotificationApplicationService;
import com.timecontour.notifications.internal.service.NotificationNotFoundException;

import java.util.Set;
import java.util.UUID;
import com.timecontour.notifications.internal.dto.NotificationUnreadView;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationApplicationServiceImpl implements NotificationApplicationService {
    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;
    private final Pagination pagination;

    /**
     * Инициализирует сервис уведомлений репозиторием и общими настройками пагинации.
     */
    public NotificationApplicationServiceImpl(NotificationRepository notificationRepository, Pagination pagination,
                                              NotificationMapper notificationMapper) {
        this.notificationRepository = notificationRepository;
        this.pagination = pagination;
        this.notificationMapper = notificationMapper;
    }

    /**
     * Возвращает последние уведомления пользователя.
     */
    public NotificationFeed listForUser(UUID userId, Integer page) {
        Page<UserNotification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId, pagination.request(page));
        return new NotificationFeed(notifications.stream().map(notificationMapper::toView).toList(),
            notifications.getTotalElements(), notificationRepository.countByUserIdAndReadFalse(userId));
    }

    /** Обновляет только принадлежащие пользователю уведомления; повтор безопасен. */
    @Transactional
    public NotificationUnreadView markSeen(UUID userId, Set<UUID> ids) {
        notificationRepository.markSeen(userId, ids);
        return new NotificationUnreadView(notificationRepository.countByUserIdAndReadFalse(userId));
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
