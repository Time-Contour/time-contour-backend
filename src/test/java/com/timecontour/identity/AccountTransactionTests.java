package com.timecontour.identity;

import com.timecontour.identity.api.UserDeleted;
import com.timecontour.identity.internal.dto.*;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.repository.UserRepository;
import com.timecontour.identity.internal.service.AuthService;
import com.timecontour.identity.internal.service.TokenService;
import com.timecontour.identity.internal.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.event.TransactionalEventListener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@Import(AccountTransactionTests.EventTestConfig.class)
@ActiveProfiles("local")
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:account-transactions;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.liquibase.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AccountTransactionTests {

    @TestConfiguration
    static class EventTestConfig {

        /**
         * Регистрирует сборщик событий учётных записей для тестов транзакций.
         */
        @Bean
        CommittedAccountEvents committedAccountEvents() {
            return new CommittedAccountEvents();
        }
    }

    static class CommittedAccountEvents {

        private final List<Object> events = new ArrayList<>();

        /**
         * Сохраняет полученное после транзакции событие удаления учётной записи.
         */
        @TransactionalEventListener
        public void deleted(UserDeleted event) {
            events.add(event);
        }
    }

    @Autowired
    private CommittedAccountEvents committedAccountEvents;

    @Autowired
    private UserService userService;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    @MockitoBean
    private TokenService tokenService;

    /**
     * Очищает список доставленных событий перед тестом.
     */
    @BeforeEach
    void clearEvents() {
        committedAccountEvents.events.clear();
    }

    /**
     * Проверяет, что приложение не создаёт лишний стандартный сервис пользователей Spring Security.
     */
    @Test
    void applicationDoesNotCreateDefaultUserDetailsService() {
        assertTrue(applicationContext.getBeansOfType(UserDetailsService.class).isEmpty());
    }

    /**
     * Проверяет откат пользователя, учётных данных и ролей при ошибке выдачи токена после сброса изменений в БД.
     */
    @Test
    void failedRegistrationRollsBackUserCredentialsAndRolesAfterFlush() {
        long users = count("users");
        long credentials = count("user_credentials");
        long roles = count("user_roles");
        failTokenIssuanceAfterFlush();

        assertThrows(IllegalStateException.class, () -> authService.register(new RegistrationRequest(
            UUID.randomUUID() + "@example.test", "correct-password", "Анна", "Иванова"
        )));

        assertEquals(users, count("users"));
        assertEquals(credentials, count("user_credentials"));
        assertEquals(roles, count("user_roles"));
        assertTrue(committedAccountEvents.events.isEmpty());
    }

    /**
     * Проверяет откат замены хеша пароля при ошибке после сброса изменений в БД.
     */
    @Test
    void failedPasswordChangeRollsBackCredentialsAfterFlush() {
        String oldHash = passwordEncoder.encode("correct-password");
        User user = userRepository.save(User.builder()
            .email(UUID.randomUUID() + "@example.test")
            .passwordHash(oldHash)
            .build());
        failTokenIssuanceAfterFlush();

        assertThrows(IllegalStateException.class, () -> authService.changePassword(
            user.getId(), new PasswordChangeRequest("correct-password", "new-password-strong")
        ));

        assertEquals(oldHash, entityManager.createNativeQuery("select password_hash from user_credentials where user_id = ?", String.class)
            .setParameter(1, user.getId()).getSingleResult());
        assertEquals(0L, entityManager.createNativeQuery("select version from user_credentials where user_id = ?", Long.class)
            .setParameter(1, user.getId()).getSingleResult());
    }

    /**
     * Проверяет атомарное сохранение учётной записи, её данных и ролей при успешной регистрации.
     */
    @Test
    void successfulRegistrationCommitsWholeAggregate() {
        String email = UUID.randomUUID() + "@example.test";
        when(tokenService.issue(any(User.class)))
            .thenReturn(new AuthResponse("test-token", "Bearer", Instant.now().plusSeconds(7200)));

        authService.register(new RegistrationRequest(
            " " + email.toUpperCase(Locale.ROOT) + " ", "correct-password", "Анна", "Иванова"
        ));

        User persisted = userRepository.findByEmail(email).orElseThrow();
        assertTrue(passwordEncoder.matches("correct-password", persisted.getCredentials().getPasswordHash()));
        assertEquals(Set.of("USER"), persisted.getRoleNames());
        assertEquals(persisted.getId(), persisted.getCredentials().getId());
        assertEquals(persisted.getId(), userRepository.findById(persisted.getId()).orElseThrow().getId());
        assertTrue(committedAccountEvents.events.isEmpty());
    }

    /**
     * Проверяет нормализацию нового адреса электронной почты и вход по нему.
     */
    @Test
    void emailChangeStoresNormalizedEmailAndLoginUsesIt() {
        String oldEmail = UUID.randomUUID() + "@example.test";
        String newEmail = UUID.randomUUID() + "@example.test";
        User user = userRepository.save(User.builder()
            .email(oldEmail)
            .passwordHash(passwordEncoder.encode("correct-password"))
            .build());
        AuthResponse response = new AuthResponse("test-token", "Bearer", Instant.now().plusSeconds(7200));
        when(tokenService.issue(any(User.class))).thenReturn(response);

        authService.changeEmail(user.getId(), new EmailChangeRequest(
            " " + newEmail.toUpperCase(Locale.ROOT) + " ", "correct-password"
        ));

        assertTrue(userRepository.findByEmail(oldEmail).isEmpty());
        assertEquals(user.getId(), userRepository.findByEmail(newEmail).orElseThrow().getId());
        assertEquals(response, authService.login(new LoginRequest(
            " " + newEmail.toUpperCase(Locale.ROOT) + " ", "correct-password"
        )));
        assertTrue(committedAccountEvents.events.isEmpty());
    }

    /**
     * Проверяет, что сохранение прежнего адреса не публикует событие изменения.
     */
    @Test
    void unchangedEmailDoesNotPublishAnEmailChangeEvent() {
        String email = UUID.randomUUID() + "@example.test";
        User user = userRepository.save(User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode("correct-password"))
            .build());

        authService.changeEmail(user.getId(), new EmailChangeRequest(
            email.toUpperCase(Locale.ROOT), "correct-password"
        ));

        assertTrue(committedAccountEvents.events.isEmpty());
    }

    /**
     * Проверяет удаление учётной записи и публикацию её идентификатора после фиксации транзакции.
     */
    @Test
    void deletionRemovesTheAccountAndPublishesItsIdAfterCommit() {
        User user = userRepository.save(User.builder()
            .email(UUID.randomUUID() + "@example.test")
            .passwordHash("test-hash")
            .build());

        userService.deleteAccount(user.getId());

        assertTrue(userRepository.findById(user.getId()).isEmpty());
        assertEquals(List.of(new UserDeleted(user.getId())), committedAccountEvents.events);
        assertEquals(0L, entityManager.createNativeQuery("select count(*) from user_credentials where user_id = ?", Long.class)
            .setParameter(1, user.getId()).getSingleResult());
        assertEquals(0L, entityManager.createNativeQuery("select count(*) from user_roles where user_id = ?", Long.class)
            .setParameter(1, user.getId()).getSingleResult());
    }

    /**
     * Настраивает подмену сервиса токенов на ошибку после принудительной синхронизации с БД.
     */
    private void failTokenIssuanceAfterFlush() {
        when(tokenService.issue(any(User.class))).thenAnswer(invocation -> {
            entityManager.flush();
            throw new IllegalStateException("Simulated token service failure");
        });
    }

    /**
     * Подсчитывает строки указанной тестовой таблицы.
     */
    private long count(String tableName) {
        return ((Number) entityManager.createNativeQuery("select count(*) from " + tableName).getSingleResult()).longValue();
    }
}
