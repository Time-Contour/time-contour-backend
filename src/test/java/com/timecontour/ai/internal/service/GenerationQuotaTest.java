package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.config.AssistantProperties;
import com.timecontour.ai.internal.repository.UsageRepository;
import com.timecontour.ai.internal.service.impl.GenerationQuotaImpl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("local")
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:quota;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.liquibase.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.demo=false"
})
class GenerationQuotaTest {
    @Autowired
    private UsageRepository repository;

    @Autowired
    private TransactionTemplate tx;

    /**
     * Проверяет применение настроенного лимита и отсутствие отрицательного остатка при его уменьшении.
     */
    @Test
    void configuredLimitIsUsedAndDecreaseCannotReturnNegativeRemaining() {
        UUID user = UUID.randomUUID();
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T15:00:00Z"), ZoneOffset.UTC);
        GenerationQuotaImpl quota = new GenerationQuotaImpl(repository, clock, new AssistantProperties(8000, 2, Duration.ofSeconds(10)));
        tx.execute(status -> quota.reserve(user));
        tx.execute(status -> quota.reserve(user));
        assertEquals(2, quota.get(user).limit());
        assertEquals(0, quota.get(user).remaining());
        assertThrows(ResponseStatusException.class, () -> tx.execute(status -> quota.reserve(user)));
        GenerationQuotaImpl reduced = new GenerationQuotaImpl(repository, clock, new AssistantProperties(8000, 1, Duration.ofSeconds(10)));
        assertEquals(0, reduced.get(user).remaining());
    }

    /**
     * Проверяет конкурентное резервирование, изоляцию пользователей, возврат квоты и её сброс в полночь.
     */
    @Test
    void concurrentLimitIsolationRefundAndMidnight() throws Exception {
        UUID user = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Instant midnight = Instant.parse("2026-12-28T21:00:00Z");
        GenerationQuotaImpl quota = new GenerationQuotaImpl(repository, Clock.fixed(midnight.minusSeconds(1), ZoneOffset.UTC), new AssistantProperties(16000, 50, Duration.ofSeconds(165)));
        assertEquals(midnight, quota.get(user).resetsAt());
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<? extends Future<?>> results = IntStream.range(0, 60).mapToObj(i -> pool.submit(() -> {
                try {
                    tx.execute(status -> quota.reserve(user));
                    accepted.incrementAndGet();
                } catch (ResponseStatusException e) {
                    assertEquals(429, e.getStatusCode().value());
                    rejected.incrementAndGet();
                }
            })).toList();
            for (Future<?> result : results) {
                result.get();
            }
        }
        assertEquals(50, accepted.get());
        assertEquals(10, rejected.get());
        assertEquals(0, quota.get(user).remaining());
        assertEquals(50, quota.get(other).remaining());
        GenerationQuotaImpl next = new GenerationQuotaImpl(repository, Clock.fixed(midnight, ZoneOffset.UTC), new AssistantProperties(16000, 50, Duration.ofSeconds(165)));
        assertEquals(50, next.get(user).remaining());
        LocalDate day = tx.execute(status -> next.reserve(user));
        tx.executeWithoutResult(status -> next.refund(user, day.minusDays(1)));
        assertEquals(49, next.get(user).remaining());
        tx.executeWithoutResult(status -> next.refund(user, day));
        assertEquals(50, next.get(user).remaining());
    }
}
