package com.timecontour.construction.internal.risk;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DeepSeekIntegrationTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
    void productionProviderReturnsSchemaValidatedJson() {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        String baseUrl = System.getenv().getOrDefault("DEEPSEEK_BASE_URL", "https://api.deepseek.com");
        String model = System.getenv().getOrDefault("DEEPSEEK_MODEL", "deepseek-flash");

        DeepSeekRiskExplanationProvider provider = new DeepSeekRiskExplanationProvider(
                new ObjectMapper(),
                Clock.systemUTC(),
                baseUrl,
                apiKey,
                model,
                Duration.ofSeconds(35)
        );

        RiskContext context = new RiskContext(
                "TEST-001",
                "Прокладка кабеля",
                "HIGH",
                LocalDate.of(2027, 1, 5),
                LocalDate.of(2027, 1, 11),
                4,
                new BigDecimal("300"),
                "м",
                new BigDecimal("75"),
                new BigDecimal("100"),
                List.of("Фактический темп ниже требуемого"),
                List.of("Ожидание поставки кабеля"),
                List.of("TEST-002 — Испытания электрики")
        );

        RiskInsight result = provider.explain(context);

        assertEquals("DEEPSEEK", result.source());
        assertFalse(result.summary().isBlank());
        assertFalse(result.recommendedActions().isEmpty());
    }
}
