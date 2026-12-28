package com.timecontour.ai.internal.quota;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GenerationQuota {
    private static final int LIMIT = 50;
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public record Usage(int limit, int remaining, Instant resetsAt) {}

    public Usage get(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        int used = jdbc.queryForObject("""
                SELECT COALESCE(MAX(used), 0) FROM ai_usage WHERE user_id = ? AND usage_day = ?
                """, Integer.class, userId, day);
        return new Usage(LIMIT, LIMIT - used, day.plusDays(1).atStartOfDay(ZONE).toInstant());
    }

    // One row per account. The conditional update serializes competing requests across instances.
    @Transactional
    public LocalDate reserve(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        jdbc.update("""
                INSERT INTO ai_usage (user_id, usage_day, used) VALUES (?, ?, 0)
                ON CONFLICT DO NOTHING
                """, userId, day);
        int changed = jdbc.update("""
                UPDATE ai_usage
                   SET used = CASE WHEN usage_day < ? THEN 1 ELSE used + 1 END, usage_day = ?
                 WHERE user_id = ? AND (usage_day < ? OR (usage_day = ? AND used < ?))
                """, day, day, userId, day, day, LIMIT);
        if (changed == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Лимит генераций исчерпан. Он обновится в 00:00 по Москве.");
        }
        return day;
    }

    public void refund(UUID userId, LocalDate day) {
        jdbc.update("""
                UPDATE ai_usage SET used = used - 1
                 WHERE user_id = ? AND usage_day = ? AND used > 0
                """, userId, day);
    }
}
