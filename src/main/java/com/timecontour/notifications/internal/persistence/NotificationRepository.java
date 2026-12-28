package com.timecontour.notifications.internal.persistence;

import com.timecontour.notifications.internal.application.port.out.NotificationStore;
import com.timecontour.notifications.internal.domain.UserNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<UserNotification, UUID>, NotificationStore {
    @Override
    List<UserNotification> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);
    @Override
    Optional<UserNotification> findByIdAndUserId(UUID id, UUID userId);
}