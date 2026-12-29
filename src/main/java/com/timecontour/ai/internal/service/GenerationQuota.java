package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.dto.GenerationUsage;
import java.time.LocalDate;
import java.util.UUID;

public interface GenerationQuota {
    /**
     * Returns the user's remaining daily generation quota.
     */
    GenerationUsage get(UUID userId);

    /**
     * Atomically reserves quota or rejects the operation when the daily limit is reached.
     */
    LocalDate reserve(UUID userId);

    /**
     * Restores one generation reservation for the matching usage day.
     */
    void refund(UUID userId, LocalDate day);
}
