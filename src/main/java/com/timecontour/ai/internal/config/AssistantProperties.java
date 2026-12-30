package com.timecontour.ai.internal.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки контекста, суточной квоты и максимальной длительности генерации.
 */
@ConfigurationProperties("app.ai.assistant")
public record AssistantProperties(int contextMaxCharacters, int dailyLimit, Duration streamTimeout) {
    /**
     * Проверяет допустимые размеры контекста, дневную квоту и время ожидания потока при запуске приложения.
     */
    public AssistantProperties {
        if (contextMaxCharacters < ChatRequestLimits.MAX_MESSAGE_CHARACTERS
            || contextMaxCharacters > ChatRequestLimits.MAX_MESSAGE_CHARACTERS * ChatRequestLimits.MAX_MESSAGES
            || dailyLimit < 1 || streamTimeout == null || streamTimeout.isNegative() || streamTimeout.isZero()) {
            throw new IllegalArgumentException("Invalid assistant settings");
        }
    }
}
