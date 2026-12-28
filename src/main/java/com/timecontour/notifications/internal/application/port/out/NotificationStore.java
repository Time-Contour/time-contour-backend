package com.timecontour.notifications.internal.application.port.out;

import com.timecontour.notifications.internal.domain.UserNotification;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationStore {
    List<UserNotification> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<UserNotification> findByIdAndUserId(UUID id, UUID userId);
    UserNotification save(UserNotification notification);
}