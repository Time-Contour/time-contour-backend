package com.timecontour.ai.internal.service.impl;

import com.timecontour.ai.internal.config.AssistantProperties;
import com.timecontour.ai.internal.dto.GenerationUsage;
import com.timecontour.ai.internal.repository.UsageRepository;
import com.timecontour.ai.internal.service.GenerationQuota;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class GenerationQuotaImpl implements GenerationQuota {
    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private final UsageRepository usageRepository;

    private final Clock clock;

    private final AssistantProperties assistantProperties;

    /**
     * Возвращает остаток суточной квоты генераций пользователя.
     */
    public GenerationUsage get(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        int used = usageRepository.used(userId, day);
        return new GenerationUsage(assistantProperties.dailyLimit(), Math.max(0, assistantProperties.dailyLimit() - used), day.plusDays(1).atStartOfDay(ZONE).toInstant());
    }

    // Одна запись на учётную запись. Условное обновление упорядочивает конкурирующие запросы разных экземпляров приложения.

    /**
     * Атомарно резервирует генерацию или отклоняет запрос при исчерпании суточного лимита.
     */
    @Transactional
    public LocalDate reserve(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZONE));
        usageRepository.initialize(userId, day);
        if (usageRepository.reserve(userId, day, assistantProperties.dailyLimit()) == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Лимит генераций исчерпан. Он обновится в 00:00 по Москве.");
        }
        return day;
    }

    /**
     * Возвращает одну зарезервированную генерацию в квоту за соответствующий день.
     */
    @Transactional
    public void refund(UUID userId, LocalDate day) {
        usageRepository.refund(userId, day);
    }
}
