package com.timecontour.projects.internal.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.UUID;

import lombok.Getter;

/**
 * Суточный бюджет фонового анализа, отдельный от данных проекта и квоты чата.
 */
@Entity
@Getter
@Table(name = "project_ai_usage")
public class ProjectAiUsage {
    @Id
    private UUID projectId;

    private LocalDate usageDay;

    private int used;

    private int dailyLimit;

    /**
     * Конструктор для восстановления бюджета проекта средствами JPA.
     */
    protected ProjectAiUsage() {
    }

    /**
     * Инициализирует отдельный счётчик AI-квоты проекта с заданным дневным лимитом.
     */
    public ProjectAiUsage(UUID projectId, int dailyLimit) {
        this.projectId = projectId;
        this.dailyLimit = dailyLimit;
    }

    /**
     * Резервирует одну генерацию под блокировкой проекта.
     */
    public boolean reserve(LocalDate day) {
        if (!day.equals(usageDay)) {
            usageDay = day;
            used = 0;
        }
        if (used >= dailyLimit) {
            return false;
        }
        used++;
        return true;
    }
}
