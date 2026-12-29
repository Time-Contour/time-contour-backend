package com.timecontour.ai.internal.controller;

import com.timecontour.ai.internal.dto.GenerationUsageResponse;
import com.timecontour.ai.internal.service.GenerationUsageService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class UsageController {
    private final GenerationUsageService generationUsageService;

    /**
     * Возвращает суточную квоту генераций и сведения о провайдере анализа рисков.
     */
    @GetMapping("/api/v1/assistant/usage")
    public GenerationUsageResponse usage(@AuthenticationPrincipal UUID userId) {
        return generationUsageService.usage(userId);
    }
}
