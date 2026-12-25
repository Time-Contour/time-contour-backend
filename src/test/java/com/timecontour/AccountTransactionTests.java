package com.timecontour;

import com.timecontour.dto.AuthRequests;
import com.timecontour.dto.AuthResponse;
import com.timecontour.entity.User;
import com.timecontour.repository.UserRepository;
import com.timecontour.service.AuthService;
import com.timecontour.service.TokenService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:account-transactions;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AccountTransactionTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @MockitoBean
    private TokenService tokenService;

    @Test
    void applicationDoesNotCreateDefaultUserDetailsService() {
        assertTrue(applicationContext.getBeansOfType(UserDetailsService.class).isEmpty());
    }

    @Test
    void failedRegistrationRollsBackUserCredentialsAndRolesAfterFlush() {
        long users = count("users");
        long credentials = count("user_credentials");
        long roles = count("user_roles");
        failTokenIssuanceAfterFlush();

        assertThrows(IllegalStateException.class, () -> authService.register(new AuthRequests.Register(
                UUID.randomUUID() + "@example.test", "correct-password", "Анна", "Иванова"
        )));

        assertEquals(users, count("users"));
        assertEquals(credentials, count("user_credentials"));
        assertEquals(roles, count("user_roles"));
    }

    @Test
    void failedPasswordChangeRollsBackCredentialsAfterFlush() {
        String oldHash = passwordEncoder.encode("correct-password");
        User user = userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@example.test")
                .passwordHash(oldHash)
                .build());
        failTokenIssuanceAfterFlush();

        assertThrows(IllegalStateException.class, () -> authService.changePassword(
                user.getId(), new AuthRequests.PasswordChange("correct-password", "new-password-strong")
        ));

        assertEquals(oldHash, jdbcTemplate.queryForObject(
                "select password_hash from user_credentials where user_id = ?", String.class, user.getId()
        ));
        assertEquals(0L, jdbcTemplate.queryForObject(
                "select version from user_credentials where user_id = ?", Long.class, user.getId()
        ));
    }

    @Test
    void successfulRegistrationCommitsWholeAggregate() {
        String email = UUID.randomUUID() + "@example.test";
        when(tokenService.issue(any(User.class)))
                .thenReturn(new AuthResponse("test-token", "Bearer", Instant.now().plusSeconds(7200)));

        authService.register(new AuthRequests.Register(
                " " + email.toUpperCase(Locale.ROOT) + " ", "correct-password", "Анна", "Иванова"
        ));

        User persisted = userRepository.findByEmail(email).orElseThrow();
        assertTrue(passwordEncoder.matches("correct-password", persisted.getCredentials().getPasswordHash()));
        assertEquals(java.util.Set.of("USER"), persisted.getRoleNames());
        assertEquals(persisted.getId(), persisted.getCredentials().getId());
    }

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

        authService.changeEmail(user.getId(), new AuthRequests.EmailChange(
                " " + newEmail.toUpperCase(Locale.ROOT) + " ", "correct-password"
        ));

        assertTrue(userRepository.findByEmail(oldEmail).isEmpty());
        assertEquals(user.getId(), userRepository.findByEmail(newEmail).orElseThrow().getId());
        assertEquals(response, authService.login(new AuthRequests.Login(
                " " + newEmail.toUpperCase(Locale.ROOT) + " ", "correct-password"
        )));
    }

    private void failTokenIssuanceAfterFlush() {
        when(tokenService.issue(any(User.class))).thenAnswer(invocation -> {
            entityManager.flush();
            throw new IllegalStateException("Simulated token service failure");
        });
    }

    private long count(String tableName) {
        return jdbcTemplate.queryForObject("select count(*) from " + tableName, Long.class);
    }
}
