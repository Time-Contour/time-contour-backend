package com.timecontour.tasks.internal.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Лимиты и интервалы фонового анализа задач. */
@ConfigurationProperties("app.risk.analysis")
public record TaskAnalysisProperties(Duration leaseDuration, Duration refreshInterval, Duration retryInterval,
                                     int maxAttempts, int batchSize, int maxGroupDepth, int maxGroupSize,
                                     int historyDays, int recentComments) {
    public TaskAnalysisProperties {
        if (!positive(leaseDuration) || !positive(refreshInterval) || !positive(retryInterval)
            || maxAttempts < 1 || maxAttempts > 100 || batchSize < 1 || batchSize > 1_000
            || maxGroupDepth < 0 || maxGroupDepth > 12 || maxGroupSize < 1 || maxGroupSize > 16
            || historyDays < 1 || historyDays > 365 || recentComments < 1 || recentComments > 100) {
            throw new IllegalArgumentException("Invalid task analysis settings");
        }
    }

    private static boolean positive(Duration duration) {
        return duration != null && !duration.isNegative() && !duration.isZero();
    }
}
