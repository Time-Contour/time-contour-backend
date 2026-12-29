package com.timecontour.notifications.internal.repository;

import com.timecontour.notifications.internal.entity.UserNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<UserNotification, UUID> {
    long countByUserId(UUID userId);
    List<UserNotification> findTop50ByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<UserNotification> findByIdAndUserId(UUID id, UUID userId);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value="""
            insert into user_notifications(id,user_id,message,kind,is_read,created_at)
            values(:id,:user,:message,:kind,false,:now) on conflict do nothing
            """,nativeQuery=true)
    int deliver(UUID id,UUID user,String message,String kind,java.time.Instant now);
}
