package com.timecontour.ai.internal.web;

import com.timecontour.ai.internal.application.GenerationUsageService;
import com.timecontour.ai.internal.application.GenerationUsageService.UsageView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class UsageController {
    private final GenerationUsageService usageService;

    @GetMapping("/api/v1/assistant/usage")
    public UsageView usage(@AuthenticationPrincipal UUID userId) {
        return usageService.usage(userId);
    }
}
