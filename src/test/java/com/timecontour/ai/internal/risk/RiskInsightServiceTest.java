package com.timecontour.ai.internal.risk;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.RiskInsight;
import com.timecontour.ai.internal.quota.GenerationQuota;
import com.timecontour.ai.internal.risk.mock.MockRiskExplanationProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class RiskInsightServiceTest {

    @Test
    void exhaustedQuotaStopsRealProviderBeforeFallback() {
        var quota = mock(GenerationQuota.class);
        var provider = mock(RiskExplanationProvider.class);
        var user = UUID.randomUUID();
        when(provider.usesModel()).thenReturn(true);
        when(quota.reserve(user)).thenThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS));
        var service = new RiskInsightService(provider, Clock.systemUTC(), quota);
        assertThrows(ResponseStatusException.class, () -> service.explain(user, context()));
        verify(provider, never()).explain(any());
    }

    @Test
    void localExplanationDoesNotConsumeQuota() {
        var quota = mock(GenerationQuota.class);
        var clock = Clock.systemUTC();
        var service = new RiskInsightService(new MockRiskExplanationProvider(clock), clock, quota);
        assertEquals("LOCAL_MOCK", service.explain(UUID.randomUUID(), context()).source());
        verifyNoInteractions(quota);
    }

    @Test
    void fallsBackToRulesWhenAiProviderFails() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC);
        RiskExplanationProvider failingProvider = context -> {
            throw new IllegalStateException("provider unavailable");
        };
        var quota = mock(GenerationQuota.class);
        var user = UUID.randomUUID();
        var day = LocalDate.now(clock);
        when(quota.reserve(user)).thenReturn(day);
        RiskInsightService service = new RiskInsightService(failingProvider, clock, quota);
        RiskInsight insight = service.explain(user, context());
        verify(quota).refund(user, day);

        assertEquals("RULES_FALLBACK", insight.source());
        assertTrue(insight.summary().toLowerCase().contains("числовой прогноз"));
        assertEquals(clock.instant(), insight.analyzedAt());
    }

    private RiskContext context() {
        return new RiskContext(
                "W-002", "Укладка плитки", "HIGH",
                LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 12), 4,
                new BigDecimal("140"), "м²", new BigDecimal("15"), new BigDecimal("23.333"),
                List.of("Темп ниже требуемого"), List.of("Ожидание клея"), List.of("W-003")
        );
    }
}
