package com.timecontour.ai.internal.service;

import com.timecontour.ai.internal.dto.GenerationUsageResponse;

import java.util.UUID;

public interface GenerationUsageService {
    /**
     * Возвращает дневную квоту ассистента, оставшееся число генераций, время сброса и сведения о доступности AI-провайдера.
     */
    GenerationUsageResponse usage(UUID userId);
}
