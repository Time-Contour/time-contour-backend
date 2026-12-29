package com.timecontour.ai.internal.quota;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GenerationQuotaTest {
    @Test
    void migrationConcurrentLimitIsolationRefundAndMidnight() throws Exception {
        var db = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        var jdbc = new JdbcTemplate(db);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(db));
        jdbc.execute("CREATE TABLE users (id UUID PRIMARY KEY)");
        var migration = new SpringLiquibase();
        migration.setDataSource(db);
        migration.setChangeLog("classpath:db/changelog/migrations/008-ai-usage.yaml");
        migration.afterPropertiesSet();

        var user = UUID.randomUUID();
        var other = UUID.randomUUID();
        jdbc.update("INSERT INTO users VALUES (?), (?)", user, other);
        var midnight = Instant.parse("2026-12-28T21:00:00Z");
        var quota = new GenerationQuota(new UsageRepository(jdbc), Clock.fixed(midnight.minusSeconds(1), ZoneOffset.UTC));
        assertEquals(midnight, quota.get(user).resetsAt());
        var accepted = new AtomicInteger();
        var rejected = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(8)) {
            var results = java.util.stream.IntStream.range(0, 60).mapToObj(i -> pool.submit(() -> {
                try {
                    tx.execute(status -> quota.reserve(user));
                    accepted.incrementAndGet();
                } catch (ResponseStatusException e) {
                    assertEquals(429, e.getStatusCode().value());
                    rejected.incrementAndGet();
                }
            })).toList();
            for (var result : results) result.get();
        }
        assertEquals(50, accepted.get());
        assertEquals(10, rejected.get());
        assertEquals(0, quota.get(user).remaining());
        assertEquals(50, quota.get(other).remaining());
        var next = new GenerationQuota(new UsageRepository(jdbc), Clock.fixed(midnight, ZoneOffset.UTC));
        assertEquals(50, next.get(user).remaining());
        var day = next.reserve(user);
        next.refund(user, day.minusDays(1));
        assertEquals(49, next.get(user).remaining());
        next.refund(user, day);
        assertEquals(50, next.get(user).remaining());
    }
}
