package com.timecontour.construction.internal.risk;

import com.timecontour.construction.internal.application.port.out.RiskExplanationProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
@ActiveProfiles("prod")
@EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
class DeepSeekIntegrationTest {

    @Autowired
    private RiskExplanationProvider provider;

    @Test
    void productionProviderReturnsSchemaValidatedJson() {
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
