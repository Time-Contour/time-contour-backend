package com.timecontour.ai.internal.quota;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

    private final UsageRepository repository;
    private final Clock clock;

    public record Usage(int limit, int remaining, Instant resetsAt) {}

    public Usage get(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        int used = repository.used(userId, day);
        return new Usage(LIMIT, LIMIT - used, day.plusDays(1).atStartOfDay(ZONE).toInstant());
    }

    // One row per account. The conditional update serializes competing requests across instances.
    @Transactional
    public LocalDate reserve(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        if (!repository.reserve(userId, day, LIMIT)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Лимит генераций исчерпан. Он обновится в 00:00 по Москве.");
        }
        return day;
    }

    public void refund(UUID userId, LocalDate day) {
        repository.refund(userId, day);
    }
}
