package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.dto.GenerationUsage;

import java.time.LocalDate;
import java.util.UUID;

public interface GenerationQuota {
    /**
     * Возвращает остаток суточной квоты генераций пользователя.
     */
    GenerationUsage get(UUID userId);

    /**
     * Атомарно резервирует генерацию или отклоняет запрос при исчерпании суточного лимита.
     */
    LocalDate reserve(UUID userId);

    /**
     * Возвращает одну зарезервированную генерацию в квоту за соответствующий день.
     */
    void refund(UUID userId, LocalDate day);
}
