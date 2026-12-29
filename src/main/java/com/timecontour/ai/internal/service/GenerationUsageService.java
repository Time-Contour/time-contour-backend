package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.dto.GenerationUsageResponse;
import java.util.UUID;

public interface GenerationUsageService {
    /**
     * Возвращает суточную квоту генераций и сведения о провайдере анализа рисков.
     */
    GenerationUsageResponse usage(UUID userId);
}
