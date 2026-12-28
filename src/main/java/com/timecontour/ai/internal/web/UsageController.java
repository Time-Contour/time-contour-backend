package com.timecontour.ai.internal.web;

import com.timecontour.ai.internal.quota.GenerationQuota;
import com.timecontour.ai.internal.risk.RiskExplanationProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class UsageController {
    private final GenerationQuota quota;
    private final RiskExplanationProvider risks;

    public record UsageView(int limit, int remaining, Instant resetsAt, boolean riskUsesModel) {}

    @GetMapping("/api/v1/assistant/usage")
    public UsageView usage(@AuthenticationPrincipal UUID userId) {
        var usage = quota.get(userId);
        return new UsageView(usage.limit(), usage.remaining(), usage.resetsAt(), risks.usesModel());
    }
}
