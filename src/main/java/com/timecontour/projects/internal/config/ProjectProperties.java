package com.timecontour.projects.internal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Начальный суточный бюджет анализа для новых проектов.
 */
@ConfigurationProperties("app.projects")
public record ProjectProperties(int defaultAiDailyLimit) {
    /**
     * Проверяет положительный дневной лимит фоновых AI-запросов проекта.
     */
    public ProjectProperties {
        if (defaultAiDailyLimit < 1) {
            throw new IllegalArgumentException("Invalid project AI budget");
        }
    }
}
