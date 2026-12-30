package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.internal.entity.NotificationKind;

import com.timecontour.notifications.internal.repository.NotificationRepository;
import com.timecontour.projects.api.ProjectAccess;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
class Delivery {
    private final NotificationRepository notificationRepository;
    private final ProjectAccess projectAccess;
    private final Clock clock;

    /**
     * Доставляет уведомление после проверки, что получатель остаётся участником проекта.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(UUID event, UUID project, UUID user, String message, NotificationKind kind) {
        if (!projectAccess.participant(project, user)) {
            return;
        }
        UUID id = UUID.nameUUIDFromBytes((event + ":" + user + ":" + kind.value()).getBytes(StandardCharsets.UTF_8));
        notificationRepository.deliver(id, user, message, kind.value(), clock.instant());
    }
}
