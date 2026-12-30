package com.timecontour.notifications.internal.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", indexes = {
    @Index(name = "notifications_user_created_idx", columnList = "user_id, created_at")
})
public class UserNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, length = 16)
    @Convert(converter = NotificationKindConverter.class)
    private NotificationKind kind;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Конструктор для восстановления уведомления средствами JPA.
     */
    protected UserNotification() {
    }

    /**
     * Создаёт непрочитанное уведомление указанного получателя с текстом и типом.
     */
    public UserNotification(UUID userId, String message, NotificationKind kind) {
        this.userId = userId;
        this.message = message;
        this.kind = kind;
        this.read = false;
        this.createdAt = Instant.now();
    }

    /**
     * Возвращает идентификатор уведомления.
     */
    public UUID getId() {
        return id;
    }

    /**
     * Возвращает идентификатор получателя.
     */
    public UUID getUserId() {
        return userId;
    }

    /**
     * Возвращает текст уведомления.
     */
    public String getMessage() {
        return message;
    }

    /**
     * Возвращает тип уведомления.
     */
    public NotificationKind getKind() {
        return kind;
    }

    /**
     * Показывает, прочитано ли уведомление.
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Возвращает время создания уведомления.
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    public void markRead() {
        this.read = true;
    }
}
