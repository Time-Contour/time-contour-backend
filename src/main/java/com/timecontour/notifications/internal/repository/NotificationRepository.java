package com.timecontour.notifications.internal.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.timecontour.notifications.internal.entity.UserNotification;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<UserNotification, UUID> {
    /**
     * Подсчитывает уведомления пользователя.
     */
    long countByUserId(UUID userId);

    /**
     * Возвращает страницу последних уведомлений указанного пользователя.
     */
    Page<UserNotification> findByUserIdOrderByCreatedAtDescIdDesc(UUID userId, Pageable pageable);

    /**
     * Подсчитывает все непрочитанные уведомления пользователя.
     */
    long countByUserIdAndReadFalse(UUID userId);

    /**
     * Находит запись по идентификатору и идентификатору пользователя.
     */
    Optional<UserNotification> findByIdAndUserId(UUID id, UUID userId);

    /** Помечает показанные уведомления только указанного пользователя одним запросом. */
    @Modifying
    @Query("update UserNotification n set n.read = true where n.userId = :userId and n.id in :ids and n.read = false")
    int markSeen(UUID userId, Set<UUID> ids);

    /**
     * Сохраняет уведомление идемпотентно: повторная доставка с тем же идентификатором не создаёт дубликат.
     */
    @Modifying
    @Query(value = """
        insert into notifications(id, user_id, message, kind, is_read, created_at)
        values(:id, :user, :message, :kind, false, :now) on conflict do nothing
        """, nativeQuery = true)
    int deliver(UUID id, UUID user, String message, String kind, Instant now);
}
