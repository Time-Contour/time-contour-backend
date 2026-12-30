package com.timecontour.ai.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ai_usage")
public class AiUsage {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "usage_day", nullable = false)
    private LocalDate day;

    @Column(nullable = false)
    private int used;

    /**
     * Конструктор для восстановления записи учёта генераций средствами JPA.
     */
    protected AiUsage() {
    }
}
