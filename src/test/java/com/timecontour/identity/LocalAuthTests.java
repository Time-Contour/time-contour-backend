package com.timecontour.identity;

import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.timecontour.identity.internal.config.JwtConfig;
import com.timecontour.identity.internal.dto.*;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.repository.UserRepository;
import com.timecontour.identity.internal.service.TokenService;
import com.timecontour.identity.internal.service.exception.AccountException;
import com.timecontour.identity.internal.service.impl.AuthServiceImpl;
import com.timecontour.identity.internal.service.impl.TokenServiceImpl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LocalAuthTests {

    private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");

    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private UserRepository userRepository;

    private JwtConfig jwtConfig;

    private TokenService tokenService;

    private TokenService verificationService;

    private User user;

    /**
     * Инициализирует тестовые репозитории, часы и сервисы выпуска и проверки токенов.
     */
    @BeforeEach
    void setup() {
        userRepository = mock(UserRepository.class);
        jwtConfig = new JwtConfig();
        javax.crypto.SecretKey jwtSecretKey = jwtConfig.jwtSecretKey(TEST_SECRET);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        tokenService = new TokenServiceImpl(jwtSecretKey, clock, "test-issuer", 7200);
        verificationService = tokenService;
        user = User.builder()
            .email("user@example.test")
            .firstName("Иван")
            .lastName("Иванов")
            .passwordHash("password-hash")
            .build();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
    }

    /**
     * Проверяет внутренний идентификатор, роли и двухчасовой срок действия подписанного токена.
     */
    @Test
    void signedTokenContainsInternalIdRolesAndExactlyTwoHours() throws Exception {
        AuthResponse response = tokenService.issue(user);
        JWTClaimsSet claims = SignedJWT.parse(response.accessToken()).getJWTClaimsSet();
        UsernamePasswordAuthenticationToken authenticatedUser = verificationService.verify(response.accessToken());

        assertEquals(user.getId(), authenticatedUser.getPrincipal());
        assertEquals(user.getId().toString(), claims.getSubject());
        assertEquals(List.of("USER"), claims.getStringListClaim("roles"));
        assertEquals(Duration.ofHours(2), Duration.between(
            claims.getIssueTime().toInstant(),
            claims.getExpirationTime().toInstant()
        ));
        assertEquals("HS256", SignedJWT.parse(response.accessToken()).getHeader().getAlgorithm().getName());
        assertFalse(claims.getClaims().containsKey("email"));
        assertFalse(claims.getClaims().containsKey("password"));
        assertFalse(claims.getClaims().containsKey("ver"));
    }

    /**
     * Проверяет отклонение подписанного токена без субъекта.
     */
    @Test
    void signedTokenWithoutSubjectIsRejectedAsBadCredentials() throws Exception {
        SignedJWT original = SignedJWT.parse(tokenService.issue(user).accessToken());
        JWTClaimsSet claims = new JWTClaimsSet.Builder(original.getJWTClaimsSet())
            .subject(null)
            .build();
        SignedJWT withoutSubject = new SignedJWT(original.getHeader(), claims);
        withoutSubject.sign(new MACSigner(jwtConfig.jwtSecretKey(TEST_SECRET)));

        assertThrows(BadCredentialsException.class, () -> tokenService.verify(withoutSubject.serialize()));
    }

    /**
     * Проверяет невозможность аутентификации с изменённой подписью или полезной нагрузкой JWT.
     */
    @Test
    void forgedSignatureAndPayloadAreRejected() {
        String token = tokenService.issue(user).accessToken();
        String[] parts = token.split("\\.");
        parts[2] = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        String badSignature = String.join(".", parts);

        assertThrows(BadCredentialsException.class, () -> verificationService.verify(badSignature));

        parts = token.split("\\.");
        parts[1] = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"sub\":\"admin\",\"roles\":[\"ADMIN\"]}".getBytes());
        String forged = String.join(".", parts);

        assertThrows(BadCredentialsException.class, () -> verificationService.verify(forged));
    }

    /**
     * Проверяет обязательную проверку срока действия и издателя JWT.
     */
    @Test
    void expiryAndIssuerAreEnforced() {
        String token = tokenService.issue(user).accessToken();
        javax.crypto.SecretKey jwtSecretKey = jwtConfig.jwtSecretKey(TEST_SECRET);
        TokenServiceImpl expiredVerifier = new TokenServiceImpl(
            jwtSecretKey,
            Clock.fixed(NOW.plusSeconds(7200), ZoneOffset.UTC),
            "test-issuer", 7200
        );
        TokenServiceImpl foreignVerifier = new TokenServiceImpl(
            jwtSecretKey,
            Clock.fixed(NOW, ZoneOffset.UTC),
            "foreign", 7200
        );

        assertThrows(BadCredentialsException.class, () -> expiredVerifier.verify(token));
        assertThrows(BadCredentialsException.class, () -> foreignVerifier.verify(token));
    }

    /**
     * Проверяет получение аутентификации из подписанных утверждений JWT без запросов к БД.
     */
    @Test
    void verificationUsesTokenClaimsWithoutDatabaseQueries() {
        String token = tokenService.issue(user).accessToken();
        ReflectionTestUtils.setField(user, "credentials", null);
        user.addRole(RoleName.ADMIN);

        UsernamePasswordAuthenticationToken authentication = verificationService.verify(token);

        assertEquals(user.getId(), authentication.getPrincipal());
        assertEquals(List.of("ROLE_USER"), authentication.getAuthorities().stream()
            .map(authority -> authority.getAuthority())
            .toList());
        verifyNoInteractions(userRepository);
    }

    /**
     * Проверяет отклонение JWT с отсутствующими, неизвестными или некорректными ролями.
     */
    @Test
    void signedTokensWithMissingUnknownOrMalformedRolesAreRejected() throws Exception {
        SignedJWT original = SignedJWT.parse(tokenService.issue(user).accessToken());
        for (Object roles : Arrays.asList(null, List.of(), List.of("SUPERUSER"), List.of(1), Arrays.asList((String) null))) {
            JWTClaimsSet claims = new JWTClaimsSet.Builder(original.getJWTClaimsSet())
                .claim("roles", roles)
                .build();
            SignedJWT invalid = new SignedJWT(original.getHeader(), claims);
            invalid.sign(new MACSigner(jwtConfig.jwtSecretKey(TEST_SECRET)));

            assertThrows(BadCredentialsException.class, () -> verificationService.verify(invalid.serialize()));
        }
    }

    /**
     * Проверяет изоляцию токенов, подписанных разными секретами окружений.
     */
    @Test
    void localAndDockerKeysCannotVerifyEachOthersTokens() {
        String token = tokenService.issue(user).accessToken();
        byte[] otherSecret = new byte[32];
        otherSecret[0] = 1;
        TokenServiceImpl localVerifier = new TokenServiceImpl(
            jwtConfig.jwtSecretKey(Base64.getEncoder().encodeToString(otherSecret)),
            Clock.fixed(NOW, ZoneOffset.UTC),
            "test-issuer", 7200
        );

        assertThrows(BadCredentialsException.class, () -> localVerifier.verify(token));
    }

    /**
     * Проверяет отказ запуска при некорректном или слишком коротком секрете подписи.
     */
    @Test
    void invalidSigningSecretFailsClosed() {
        assertThrows(IllegalStateException.class, () -> jwtConfig.jwtSecretKey("bad base64"));
        assertThrows(IllegalStateException.class, () -> jwtConfig.jwtSecretKey(
            Base64.getEncoder().encodeToString(new byte[16])
        ));
    }

    /**
     * Проверяет нормализацию почты, хеширование пароля и назначение только роли USER при регистрации.
     */
    @Test
    void registrationNormalizesEmailHashesPasswordAndAssignsOnlyUser() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
        AuthServiceImpl authService = new AuthServiceImpl(userRepository, passwordEncoder, tokenService);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User savedUser = invocation.getArgument(0);
            ReflectionTestUtils.setField(savedUser, "id", UUID.randomUUID());
            return savedUser;
        });

        AuthResponse response = authService.register(new RegistrationRequest(
            "NEW@Example.Test", "correct-password", " Анна ", " Иванова "
        ));
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertEquals("new@example.test", savedUser.getEmail());
        assertEquals("Анна", savedUser.getFirstName());
        assertEquals(Set.of("USER"), savedUser.getRoleNames());
        assertNotEquals("correct-password", savedUser.getCredentials().getPasswordHash());
        assertTrue(passwordEncoder.matches("correct-password", savedUser.getCredentials().getPasswordHash()));
        assertNotNull(response.accessToken());
    }

    /**
     * Проверяет вспомогательную проверку пароля для неизвестной учётной записи.
     */
    @Test
    void unknownAccountUsesInjectedPasswordEncoderForDummyCheck() {
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokens = mock(TokenService.class);
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");
        AuthServiceImpl authService = new AuthServiceImpl(userRepository, passwordEncoder, tokens);

        assertThrows(AccountException.class, () -> authService.login(
            new LoginRequest("unknown@example.test", "wrong-password")
        ));

        verify(passwordEncoder).matches("wrong-password", "dummy-hash");
        verifyNoInteractions(tokens);
    }

    /**
     * Проверяет отказ при дублирующейся почте и неверном пароле без выдачи токена.
     */
    @Test
    void duplicateEmailAndWrongPasswordsAreRejectedWithoutIssuingTokens() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
        AuthServiceImpl authService = new AuthServiceImpl(userRepository, passwordEncoder, tokenService);
        when(userRepository.existsByEmail(user.getEmail())).thenReturn(true);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        assertEquals(AccountException.Reason.EMAIL_ALREADY_USED, assertThrows(AccountException.class, () -> authService.register(
            new RegistrationRequest(user.getEmail(), "correct-password", "Иван", "Иванов")
        )).getReason());

        user.getCredentials().changePasswordHash(passwordEncoder.encode("correct-password"));

        assertEquals(AccountException.Reason.UNAUTHENTICATED, assertThrows(AccountException.class, () -> authService.login(
            new LoginRequest(user.getEmail(), "wrong-password")
        )).getReason());

        ReflectionTestUtils.setField(user, "credentials", null);

        assertEquals(AccountException.Reason.UNAUTHENTICATED, assertThrows(AccountException.class, () -> authService.login(
            new LoginRequest(user.getEmail(), "correct-password")
        )).getReason());
        verify(userRepository, never()).save(any());
    }

    /**
     * Проверяет сохранение действительности существующего JWT после смены пароля и обязательную проверку старого пароля.
     */
    @Test
    void passwordChangeKeepsExistingTokenValidAndRejectsWrongCurrentPassword() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
        AuthServiceImpl authService = new AuthServiceImpl(userRepository, passwordEncoder, tokenService);
        user.getCredentials().changePasswordHash(passwordEncoder.encode("correct-password"));
        when(userRepository.findWithCredentialsAndRolesById(user.getId())).thenReturn(Optional.of(user));
        String oldToken = tokenService.issue(user).accessToken();

        assertEquals(AccountException.Reason.INVALID_INPUT, assertThrows(AccountException.class, () -> authService.changePassword(
            user.getId(), new PasswordChangeRequest("wrong", "new-password-strong")
        )).getReason());
        assertEquals(AccountException.Reason.INVALID_INPUT, assertThrows(AccountException.class, () -> authService.changeEmail(
            user.getId(), new EmailChangeRequest("new@example.test", "wrong")
        )).getReason());

        AuthResponse response = authService.changePassword(user.getId(), new PasswordChangeRequest(
            "correct-password", "new-password-strong"
        ));

        assertTrue(passwordEncoder.matches("new-password-strong", user.getCredentials().getPasswordHash()));
        assertNotNull(verificationService.verify(oldToken));
        assertNotNull(verificationService.verify(response.accessToken()));
    }

    /**
     * Проверяет ограничение длины пароля в байтах UTF-8, а не только в символах.
     */
    @Test
    void passwordLimitIsUtf8BytesNotOnlyCharacters() {
        AuthServiceImpl authService = new AuthServiceImpl(
            userRepository, new BCryptPasswordEncoder(4), mock(TokenService.class)
        );

        assertThrows(AccountException.class, () -> authService.register(
            new RegistrationRequest("new@example.test", "short", "Иван", "Иванов")
        ));
        assertThrows(AccountException.class, () -> authService.register(
            new RegistrationRequest("new@example.test", "я".repeat(37), "Иван", "Иванов")
        ));
        assertDoesNotThrow(() -> authService.register(
            new RegistrationRequest("new@example.test", "я".repeat(36), "Иван", "Иванов")
        ));
    }
}
