package com.timecontour.construction.internal.risk;

import com.timecontour.construction.internal.application.RiskInsightService;
import com.timecontour.construction.internal.application.port.out.RiskExplanationProvider;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskInsightServiceTest {

    @Test
    void fallsBackToRulesWhenAiProviderFails() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC);
        RiskExplanationProvider failingProvider = context -> {
            throw new IllegalStateException("provider unavailable");
        };
        RiskInsightService service = new RiskInsightService(failingProvider, clock);
        RiskContext context = new RiskContext(
                "W-002", "Укладка плитки", "HIGH",
                LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 12), 4,
                new BigDecimal("140"), "м²", new BigDecimal("15"), new BigDecimal("23.333"),
                List.of("Темп ниже требуемого"), List.of("Ожидание клея"), List.of("W-003")
        );

        RiskInsight insight = service.explain(context);

        assertEquals("RULES_FALLBACK", insight.source());
        assertTrue(insight.summary().toLowerCase().contains("числовой прогноз"));
        assertEquals(clock.instant(), insight.analyzedAt());
    }
}
