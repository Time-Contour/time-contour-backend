package com.timecontour.ai.internal.quota;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
class UsageRepository {
    private final JdbcTemplate jdbc;

    int used(UUID userId, LocalDate day) {
        return jdbc.queryForObject("""
                SELECT COALESCE(MAX(used), 0) FROM ai_usage WHERE user_id = ? AND usage_day = ?
                """, Integer.class, userId, day);
    }

    boolean reserve(UUID userId, LocalDate day, int limit) {
        jdbc.update("""
                INSERT INTO ai_usage (user_id, usage_day, used) VALUES (?, ?, 0)
                ON CONFLICT DO NOTHING
                """, userId, day);
        int changed = jdbc.update("""
                UPDATE ai_usage
                   SET used = CASE WHEN usage_day < ? THEN 1 ELSE used + 1 END, usage_day = ?
                 WHERE user_id = ? AND (usage_day < ? OR (usage_day = ? AND used < ?))
                """, day, day, userId, day, day, limit);
        return changed == 1;
    }

    public void refund(UUID userId, LocalDate day) {
        jdbc.update("""
                UPDATE ai_usage SET used = used - 1
                 WHERE user_id = ? AND usage_day = ? AND used > 0
                """, userId, day);
    }
}
