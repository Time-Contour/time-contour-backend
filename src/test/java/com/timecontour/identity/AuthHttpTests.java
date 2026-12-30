package com.timecontour.identity;

import com.timecontour.identity.internal.config.JwtConfig;
import com.timecontour.identity.internal.config.SecurityConfig;
import com.timecontour.identity.internal.controller.ApiExceptionHandler;
import com.timecontour.identity.internal.controller.AuthController;
import com.timecontour.identity.internal.controller.UserController;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.service.AuthService;
import com.timecontour.identity.internal.service.TokenService;
import com.timecontour.identity.internal.service.UserService;
import com.timecontour.identity.internal.service.exception.AccountException.Reason;
import com.timecontour.identity.internal.service.exception.AccountException;
import com.timecontour.identity.internal.service.impl.TokenServiceImpl;
import com.timecontour.shared.ClockConfig;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map.Entry;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthHttpTests {

    private static final String LOGIN_JSON = """
        {"email":"user@example.test","password":"correct-password"}
        """;

    private static final String REGISTER_JSON = """
        {"email":"user@example.test","password":"correct-password","firstName":"Иван","lastName":"Иванов"}
        """;

    private AnnotationConfigWebApplicationContext applicationContext;

    private MockMvc mockMvc;

    private User user;

    private TokenService tokenService;

    @TestConfiguration
    @EnableWebSecurity
    @EnableWebMvc
    @Import({SecurityConfig.class, JwtConfig.class, ClockConfig.class, TokenServiceImpl.class, ApiExceptionHandler.class})
    static class TestConfig {

        /**
         * Создаёт подмену сервиса пользователей для HTTP-тестов.
         */
        @Bean
        UserService userService() {
            return mock(UserService.class);
        }

        /**
         * Создаёт подмену сервиса аутентификации.
         */
        @Bean
        AuthService authService() {
            return mock(AuthService.class);
        }

        /**
         * Создаёт контроллер профиля с тестовыми сервисами.
         */
        @Bean
        UserController userController(UserService userService, AuthService authService) {
            return new UserController(userService, authService);
        }

        /**
         * Создаёт контроллер аутентификации с тестовым сервисом.
         */
        @Bean
        AuthController authController(AuthService authService) {
            return new AuthController(authService);
        }

        /**
         * Регистрирует тестовый контроллер проверки полномочий методов.
         */
        @Bean
        AdminMethodController adminMethodController() {
            return new AdminMethodController();
        }
    }

    @RestController
    static class AdminMethodController {

        /**
         * Возвращает контрольный ответ при доступе с ролью администратора.
         */
        @GetMapping("/api/v1/method-security-test")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<String> adminOnly() {
            return ResponseEntity.ok("allowed");
        }
    }

    /**
     * Настраивает тестовый веб-контекст, безопасность и MockMvc перед каждым сценарием.
     */
    @BeforeEach
    void setup() {
        applicationContext = new AnnotationConfigWebApplicationContext();
        applicationContext.setServletContext(new MockServletContext());
        applicationContext.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
            "test",
            Map.of(
                "app.jwt.secret", Base64.getEncoder().encodeToString(new byte[32]),
                "app.jwt.issuer", "test-issuer",
                "app.jwt.access-token-ttl-seconds", "7200",
                "app.security.bcrypt-strength", "12",
                "app.security.cors-max-age-seconds", "3600",
                "app.security.auth-rate-limit.attempts", "20",
                "app.security.auth-rate-limit.window-ms", "60000",
                "app.security.auth-rate-limit.max-addresses", "10000"
            )
        ));
        applicationContext.register(TestConfig.class);
        applicationContext.refresh();
        mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
            .addFilters(applicationContext.getBean(FilterChainProxy.class))
            .build();
        tokenService = new TokenServiceImpl(
            applicationContext.getBean(SecretKey.class),
            Clock.systemUTC(),
            "test-issuer", 7200
        );
        user = User.builder()
            .email("user@example.test")
            .firstName("Иван")
            .lastName("Иванов")
            .passwordHash("hash")
            .build();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
    }

    /**
     * Закрывает тестовый веб-контекст после сценария.
     */
    @AfterEach
    void close() {
        applicationContext.close();
    }

    /**
     * Проверяет отказ в доступе к профилю без JWT, с неверным или просроченным токеном.
     */
    @Test
    void protectedProfileRejectsMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me")
                .header("Authorization", "Bearer bad.token.signature"))
            .andExpect(status().isUnauthorized());

        AuthResponse expired = new TokenServiceImpl(
            applicationContext.getBean(SecretKey.class),
            Clock.offset(Clock.systemUTC(), Duration.ofHours(-3)),
            "test-issuer", 7200
        ).issue(user);

        mockMvc.perform(get("/api/v1/users/me")
                .header("Authorization", "Bearer " + expired.accessToken()))
            .andExpect(status().isUnauthorized());
    }

    /**
     * Проверяет определение профиля по субъекту JWT без раскрытия учётных данных и лишних ролей.
     */
    @Test
    void bearerSubjectSelectsProfileWithoutExposingRolesOrCredentials() throws Exception {
        when(applicationContext.getBean(UserService.class).getCurrentUser(user.getId()))
            .thenReturn(new UserResponseDto(
                user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(), Instant.now(), user.getRoleNames()
            ));
        String accessToken = tokenService.issue(user).accessToken();

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(user.getId().toString()))
            .andExpect(jsonPath("$.email").value(user.getEmail()))
            .andExpect(jsonPath("$.roles").doesNotExist())
            .andExpect(jsonPath("$.credentials").doesNotExist());

        verify(applicationContext.getBean(UserService.class)).getCurrentUser(user.getId());
        mockMvc.perform(get("/api/v1/admin/test").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isForbidden());
    }

    /**
     * Проверяет серверные полномочия метода независимо от правил URL.
     */
    @Test
    void preAuthorizeEnforcesMethodRoleIndependentlyOfUrlRules() throws Exception {
        mockMvc.perform(get("/api/v1/method-security-test")
                .header("Authorization", "Bearer " + tokenService.issue(user).accessToken()))
            .andExpect(status().isForbidden());

        user.addRole(RoleName.ADMIN);

        mockMvc.perform(get("/api/v1/method-security-test")
                .header("Authorization", "Bearer " + tokenService.issue(user).accessToken()))
            .andExpect(status().isOk());
    }

    /**
     * Проверяет публичность, валидацию и запрет кеширования ответов входа и регистрации.
     */
    @Test
    void loginAndRegistrationArePublicValidatedAndNeverCached() throws Exception {
        AuthResponse response = tokenService.issue(user);
        AuthService authService = applicationContext.getBean(AuthService.class);
        when(authService.login(any())).thenReturn(response);
        when(authService.register(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_JSON))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.accessToken").value(response.accessToken()));
        mockMvc.perform(post("/api/v1/auth/register").contentType("application/json").content(REGISTER_JSON))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType("application/json")
                .content("{\"email\":\"bad\",\"password\":\"short\"}"))
            .andExpect(status().isBadRequest());
    }

    /**
     * Проверяет отклонение запросов входа после исчерпания числа допустимых попыток.
     */
    @Test
    void loginRateLimitRejectsExcessAttempts() throws Exception {
        when(applicationContext.getBean(AuthService.class).login(any())).thenReturn(tokenService.issue(user));
        for (int attempt = 0; attempt < 20; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_JSON))
                .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"));
    }

    /**
     * Проверяет перевод причин ошибок учётных записей в соответствующие HTTP-статусы.
     */
    @Test
    void accountFailuresAreTranslatedToHttpStatusesByControllerAdvice() throws Exception {
        AuthService authService = applicationContext.getBean(AuthService.class);
        Map<Reason, Integer> statuses = Map.of(
            AccountException.Reason.INVALID_INPUT, 400,
            AccountException.Reason.UNAUTHENTICATED, 401,
            AccountException.Reason.EMAIL_ALREADY_USED, 409
        );
        for (Entry<Reason, Integer> entry : statuses.entrySet()) {
            doThrow(new AccountException(entry.getKey(), "Account failure")).when(authService).login(any());

            mockMvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_JSON))
                .andExpect(status().is(entry.getValue()))
                .andExpect(jsonPath("$.detail").value("Account failure"));
        }
    }

    /**
     * Проверяет разрешение настроенного источника frontend и отклонение постороннего источника.
     */
    @Test
    void corsAcceptsConfiguredFrontendAndRejectsForeignOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/users/me")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mockMvc.perform(options("/api/v1/users/me")
                .header("Origin", "https://foreign.test")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
    }
}
