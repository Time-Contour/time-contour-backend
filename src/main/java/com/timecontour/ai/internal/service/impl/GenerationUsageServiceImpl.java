package com.timecontour.ai.internal.service.impl;

import com.timecontour.ai.internal.dto.GenerationUsage;
import com.timecontour.ai.internal.dto.GenerationUsageResponse;
import com.timecontour.ai.internal.service.GenerationQuota;
import com.timecontour.ai.internal.service.GenerationUsageService;
import com.timecontour.ai.internal.service.risk.RiskExplanationProvider;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GenerationUsageServiceImpl implements GenerationUsageService {
    private final GenerationQuota generationQuota;
    private final RiskExplanationProvider riskExplanationProvider;

    /**
     * Возвращает суточную квоту генераций и сведения о провайдере анализа рисков.
     */
    public GenerationUsageResponse usage(UUID userId) {
        GenerationUsage usage = generationQuota.get(userId);
        return new GenerationUsageResponse(usage.limit(), usage.remaining(), usage.resetsAt(), "DEEPSEEK".equals(riskExplanationProvider.name()));
    }
}
