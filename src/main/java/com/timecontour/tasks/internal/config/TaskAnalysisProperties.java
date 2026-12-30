package com.timecontour.tasks.internal.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Лимиты и интервалы фонового анализа задач.
 */
@ConfigurationProperties("app.risk.analysis")
public record TaskAnalysisProperties(Duration leaseDuration, Duration retryInterval,
                                     int maxAttempts, int maxGroupDepth,
                                     int recentComments) {
    /**
     * Проверяет положительные интервалы и допустимые пределы попыток, глубины графа и числа комментариев.
     */
    public TaskAnalysisProperties {
        if (!positive(leaseDuration) || !positive(retryInterval)
            || maxAttempts < 1 || maxAttempts > 3
            || maxGroupDepth < 0 || maxGroupDepth > 12
            || recentComments < 1 || recentComments > 10) {
            throw new IllegalArgumentException("Invalid task analysis settings");
        }
    }

    /**
     * Проверяет, что интервал задан и строго больше нуля.
     */
    private static boolean positive(Duration duration) {
        return duration != null && !duration.isNegative() && !duration.isZero();
    }
}
