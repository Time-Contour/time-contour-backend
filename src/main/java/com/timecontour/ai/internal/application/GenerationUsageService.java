package com.timecontour.ai.internal.application;

import com.timecontour.ai.internal.quota.GenerationQuota;
import com.timecontour.ai.internal.risk.RiskExplanationProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GenerationUsageService {
    private final GenerationQuota quota;
    private final RiskExplanationProvider risks;

    public record UsageView(int limit, int remaining, Instant resetsAt, boolean riskUsesModel) {}

    public UsageView usage(UUID userId) {
        var usage = quota.get(userId);
        return new UsageView(usage.limit(), usage.remaining(), usage.resetsAt(), "DEEPSEEK".equals(risks.name()));
    }
}
