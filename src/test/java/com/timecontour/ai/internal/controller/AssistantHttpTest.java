package com.timecontour.ai.internal.controller;

import com.timecontour.ai.internal.config.AssistantProperties;
import com.timecontour.ai.internal.dto.GenerationUsage;
import com.timecontour.ai.internal.service.GenerationQuota;
import com.timecontour.ai.internal.service.chat.AssistantChatService;
import com.timecontour.ai.internal.service.chat.impl.ChatStreamServiceImpl;
import com.timecontour.ai.internal.service.impl.GenerationUsageServiceImpl;
import com.timecontour.ai.internal.service.risk.RiskExplanationProvider;
import com.timecontour.identity.internal.config.SecurityConfig;
import com.timecontour.identity.internal.controller.ApiExceptionHandler;
import com.timecontour.identity.internal.service.TokenService;
import com.timecontour.shared.ClockConfig;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AssistantHttpTest {
    @TestConfiguration
    @EnableWebSecurity
    @EnableWebMvc
    @Import({SecurityConfig.class, ClockConfig.class, ApiExceptionHandler.class, GenerationUsageServiceImpl.class, UsageController.class})
    static class Config {
        /**
         * Предоставляет тестовые ограничения контекста и квоты ассистента.
         */
        @Bean
        AssistantProperties assistantProperties() {
            return new AssistantProperties(16000, 50, Duration.ofSeconds(165));
        }

        /**
         * Подменяет провайдер анализа рисков без сетевых вызовов.
         */
        @Bean
        RiskExplanationProvider risks() {
            return mock(RiskExplanationProvider.class);
        }

        /**
         * Предоставляет подмену сервиса JWT для HTTP-тестов.
         */
        @Bean
        TokenService tokens() {
            return mock(TokenService.class);
        }

        /**
         * Предоставляет подмену сервиса учёта дневной квоты.
         */
        @Bean
        GenerationQuota quota() {
            return mock(GenerationQuota.class);
        }

        /**
         * Предоставляет подмену сервиса подготовки диалога.
         */
        @Bean
        AssistantChatService chat() {
            return mock(AssistantChatService.class);
        }

        /**
         * Создаёт контроллер ассистента с тестовыми зависимостями.
         */
        @Bean
        AssistantController controller(AssistantChatService chat, GenerationQuota quota, AssistantProperties assistantProperties) {
            return new AssistantController(new ChatStreamServiceImpl(chat, quota, assistantProperties));
        }
    }

    /**
     * Формирует авторизованный HTTP-запрос к потоковому API ассистента с указанным сообщением.
     */
    private MockHttpServletRequestBuilder question(String content) {
        return post("/api/v1/assistant/chat").header("Authorization", "Bearer test")
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON)
            .content("""
                {"messages":[{"role":"user","content":"%s"}]}
                """.formatted(content));
    }

    /**
     * Проверяет валидацию запроса, выдачу событий SSE, ошибки асинхронного ответа и исчерпание квоты.
     */
    @Test
    void validationStreamingAsyncDispatchFailureAndLimit() throws Exception {
        try (AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                "app.security.auth-rate-limit.attempts=20", "app.security.auth-rate-limit.window-ms=60000",
                "app.security.auth-rate-limit.max-addresses=10000", "app.security.cors-max-age-seconds=3600");
            context.register(Config.class);
            context.refresh();
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(FilterChainProxy.class)).build();
            UUID user = UUID.randomUUID();
            when(context.getBean(TokenService.class).verify("test")).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated(user, null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER"))));
            GenerationQuota quota = context.getBean(GenerationQuota.class);
            AssistantChatService chat = context.getBean(AssistantChatService.class);
            mvc.perform(post("/api/v1/assistant/chat")).andExpect(status().isUnauthorized());
            mvc.perform(question(" ")).andExpect(status().isBadRequest());
            mvc.perform(question("x".repeat(4001))).andExpect(status().isBadRequest());
            verifyNoInteractions(quota);
            mvc.perform(get("/api/v1/assistant/usage")).andExpect(status().isUnauthorized());
            when(quota.get(user)).thenReturn(new GenerationUsage(50, 37,
                Instant.parse("2026-12-28T21:00:00Z")));
            mvc.perform(get("/api/v1/assistant/usage").header("Authorization", "Bearer test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(37))
                .andExpect(jsonPath("$.limit").value(50))
                .andExpect(jsonPath("$.riskUsesModel").value(false))
                .andExpect(jsonPath("$.contextMaxCharacters").value(16000))
                .andExpect(jsonPath("$.maxMessageCharacters").value(4000))
                .andExpect(jsonPath("$.maxMessages").value(20));
            LocalDate day = LocalDate.of(2026, 12, 28);
            when(quota.reserve(user)).thenReturn(day);
            when(chat.stream(any())).thenReturn(Flux.just("Два", " ", "слова\n", " конец"));
            MvcResult result = mvc.perform(question("Пример")).andExpect(request().asyncStarted()).andReturn();
            String response = mvc.perform(asyncDispatch(result)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertTrue(response.contains("\"text\":\" \"") && response.contains("слова\\n")
                && response.contains("event:done"), response);
            when(chat.stream(any())).thenReturn(Flux.error(new IllegalStateException("private")));
            MvcResult failure = mvc.perform(question("Ошибка")).andReturn();
            String error = mvc.perform(asyncDispatch(failure)).andReturn().getResponse().getContentAsString();
            assertTrue(error.contains("event:error") && !error.contains("private"), error);
            verify(quota).refund(user, day);
            clearInvocations(chat);
            when(quota.reserve(user)).thenThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS));
            mvc.perform(question("Повтор")).andExpect(status().isTooManyRequests());
            verify(chat, never()).stream(any());
        }
    }
}
