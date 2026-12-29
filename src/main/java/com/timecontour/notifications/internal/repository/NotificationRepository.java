package com.timecontour.notifications.internal.repository;

import com.timecontour.notifications.internal.entity.UserNotification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<UserNotification, UUID> {
    /**
     * Counts notifications owned by the account.
     */
    long countByUserId(UUID userId);

    /**
     * Returns up to fifty latest entries for the supplied user.
     */
    List<UserNotification> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);

    /**
     * Finds records by id and user id.
     */
    Optional<UserNotification> findByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query(value = """
        insert into user_notifications(id,user_id,message,kind,is_read,created_at)
        values(:id,:user,:message,:kind,false,:now) on conflict do nothing
        """, nativeQuery = true)
    int deliver(UUID id, UUID user, String message, String kind, Instant now);
}
