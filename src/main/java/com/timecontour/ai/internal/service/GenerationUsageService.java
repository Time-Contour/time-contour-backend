package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.dto.GenerationUsageResponse;
import java.util.UUID;

public interface GenerationUsageService {
    /**
     * Returns the daily generation quota and risk provider indicator.
     */
    GenerationUsageResponse usage(UUID userId);
}
