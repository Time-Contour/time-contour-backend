package com.timecontour.ai.internal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры запроса модели для структурированного анализа рисков.
 */
@ConfigurationProperties("app.ai.risk-model")
public record RiskModelProperties(double temperature, int maxOutputTokens) {
    /**
     * Проверяет допустимую температуру модели и положительный лимит выходных токенов.
     */
    public RiskModelProperties {
        if (!Double.isFinite(temperature) || temperature < 0 || temperature > 2 || maxOutputTokens < 1) {
            throw new IllegalArgumentException("Invalid risk model settings");
        }
    }
}
