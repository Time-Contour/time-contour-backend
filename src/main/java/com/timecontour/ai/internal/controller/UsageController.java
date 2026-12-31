package com.timecontour.ai.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.ai.internal.dto.GenerationUsageResponse;
import com.timecontour.ai.internal.service.GenerationUsageService;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI-ассистент")
@RestController
@RequiredArgsConstructor
public class UsageController {
    private final GenerationUsageService generationUsageService;

    /**
     * Возвращает дневную квоту ассистента, оставшееся число генераций, время сброса и сведения о доступности AI-провайдера.
     */
    @Operation(summary = "Возвращает дневную квоту ассистента, оставшееся число генераций, время сброса и сведения о доступности AI-провайдера")
    @GetMapping("/api/v1/assistant/usage")
    public GenerationUsageResponse usage(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return generationUsageService.usage(userId);
    }
}
