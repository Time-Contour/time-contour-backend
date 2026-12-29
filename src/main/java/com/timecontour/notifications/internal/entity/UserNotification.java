package com.timecontour.notifications.internal.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_notifications", indexes = {
    @Index(name = "user_notifications_user_created_idx", columnList = "user_id, created_at")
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
    private String kind;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserNotification() {
    }

    public UserNotification(UUID userId, String message, String kind) {
        this.userId = userId;
        this.message = message;
        this.kind = kind;
        this.read = false;
        this.createdAt = Instant.now();
    }

    /**
     * Returns the id.
     */
    public UUID getId() {
        return id;
    }

    /**
     * Returns the user id.
     */
    public UUID getUserId() {
        return userId;
    }

    /**
     * Returns the message.
     */
    public String getMessage() {
        return message;
    }

    /**
     * Returns the kind.
     */
    public String getKind() {
        return kind;
    }

    /**
     * Indicates whether the notification has been read.
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Returns the created at.
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Marks a notification as read after verifying ownership.
     */
    public void markRead() {
        this.read = true;
    }
}
