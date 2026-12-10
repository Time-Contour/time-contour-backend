package com.timecontour;

import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.timecontour.config.JwtConfig;
import com.timecontour.dto.AuthRequests;
import com.timecontour.entity.User;
import com.timecontour.enums.RoleName;
import com.timecontour.repository.UserRepository;
import com.timecontour.service.AuthService;
import com.timecontour.service.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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
import static org.mockito.Mockito.when;

class LocalAuthTests {

    private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private UserRepository userRepository;
    private JwtConfig jwtConfig;
    private TokenService tokenService;
    private TokenService verificationService;
    private User user;

    @BeforeEach
    void setup() {
        userRepository = mock(UserRepository.class);
        jwtConfig = new JwtConfig();
        var jwtSecretKey = jwtConfig.jwtSecretKey(TEST_SECRET);
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        tokenService = new TokenService(jwtSecretKey, userRepository, clock, "test-issuer");
        verificationService = tokenService;
        user = User.builder()
                .email("user@example.test")
                .firstName("Иван")
                .lastName("Иванов")
                .passwordHash("password-hash")
                .build();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    void signedTokenContainsInternalIdRolesAndExactlyTwoHours() throws Exception {
        var response = tokenService.issue(user);
        var claims = SignedJWT.parse(response.accessToken()).getJWTClaimsSet();
        var authenticatedUser = verificationService.verify(response.accessToken());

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

    @Test
    void signedTokenWithoutSubjectIsRejectedAsBadCredentials() throws Exception {
        SignedJWT original = SignedJWT.parse(tokenService.issue(user).accessToken());
        var claims = new JWTClaimsSet.Builder(original.getJWTClaimsSet())
                .subject(null)
                .build();
        SignedJWT withoutSubject = new SignedJWT(original.getHeader(), claims);
        withoutSubject.sign(new MACSigner(jwtConfig.jwtSecretKey(TEST_SECRET)));

        assertThrows(BadCredentialsException.class, () -> tokenService.verify(withoutSubject.serialize()));
    }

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

    @Test
    void expiryAndIssuerAreEnforced() {
        String token = tokenService.issue(user).accessToken();
        var jwtSecretKey = jwtConfig.jwtSecretKey(TEST_SECRET);
        var expiredVerifier = new TokenService(
                jwtSecretKey,
                userRepository,
                Clock.fixed(NOW.plusSeconds(7200), ZoneOffset.UTC),
                "test-issuer"
        );
        var foreignVerifier = new TokenService(
                jwtSecretKey,
                userRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                "foreign"
        );

        assertThrows(BadCredentialsException.class, () -> expiredVerifier.verify(token));
        assertThrows(BadCredentialsException.class, () -> foreignVerifier.verify(token));
    }

    @Test
    void deletedAccountsMissingCredentialsAndChangedRolesCannotUseOldTokens() {
        String token = tokenService.issue(user).accessToken();
        when(userRepository.findById(user.getId())).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> verificationService.verify(token));

        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        var credentials = user.getCredentials();
        ReflectionTestUtils.setField(user, "credentials", null);

        assertThrows(BadCredentialsException.class, () -> verificationService.verify(token));

        ReflectionTestUtils.setField(user, "credentials", credentials);
        user.addRole(RoleName.ADMIN);

        assertThrows(BadCredentialsException.class, () -> verificationService.verify(token));
    }

    @Test
    void localAndDockerKeysCannotVerifyEachOthersTokens() {
        String token = tokenService.issue(user).accessToken();
        byte[] otherSecret = new byte[32];
        otherSecret[0] = 1;
        var localVerifier = new TokenService(
                jwtConfig.jwtSecretKey(Base64.getEncoder().encodeToString(otherSecret)),
                userRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                "test-issuer"
        );

        assertThrows(BadCredentialsException.class, () -> localVerifier.verify(token));
    }

    @Test
    void invalidSigningSecretFailsClosed() {
        assertThrows(IllegalStateException.class, () -> jwtConfig.jwtSecretKey("bad base64"));
        assertThrows(IllegalStateException.class, () -> jwtConfig.jwtSecretKey(
                Base64.getEncoder().encodeToString(new byte[16])
        ));
    }

    @Test
    void registrationNormalizesEmailHashesPasswordAndAssignsOnlyUser() {
        var passwordEncoder = new BCryptPasswordEncoder(4);
        var authService = new AuthService(userRepository, passwordEncoder, tokenService);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User savedUser = invocation.getArgument(0);
            ReflectionTestUtils.setField(savedUser, "id", UUID.randomUUID());
            return savedUser;
        });

        var response = authService.register(new AuthRequests.Register(
                "NEW@Example.Test", "correct-password", " Анна ", " Иванова "
        ));
        var userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertEquals("new@example.test", savedUser.getEmail());
        assertEquals("Анна", savedUser.getFirstName());
        assertEquals(Set.of("USER"), savedUser.getRoleNames());
        assertNotEquals("correct-password", savedUser.getCredentials().getPasswordHash());
        assertTrue(passwordEncoder.matches("correct-password", savedUser.getCredentials().getPasswordHash()));
        assertNotNull(response.accessToken());
    }

    @Test
    void duplicateEmailAndWrongPasswordsAreRejectedWithoutIssuingTokens() {
        var passwordEncoder = new BCryptPasswordEncoder(4);
        var authService = new AuthService(userRepository, passwordEncoder, tokenService);
        when(userRepository.findByNormalizedEmail(user.getEmail())).thenReturn(Optional.of(user));

        assertEquals(409, assertThrows(ResponseStatusException.class, () -> authService.register(
                new AuthRequests.Register(user.getEmail(), "correct-password", "Иван", "Иванов")
        )).getStatusCode().value());

        user.getCredentials().setPasswordHash(passwordEncoder.encode("correct-password"));

        assertEquals(401, assertThrows(ResponseStatusException.class, () -> authService.login(
                new AuthRequests.Login(user.getEmail(), "wrong-password")
        )).getStatusCode().value());

        ReflectionTestUtils.setField(user, "credentials", null);

        assertEquals(401, assertThrows(ResponseStatusException.class, () -> authService.login(
                new AuthRequests.Login(user.getEmail(), "correct-password")
        )).getStatusCode().value());
        verify(userRepository, never()).save(any());
    }

    @Test
    void passwordChangeKeepsExistingTokenValidAndRejectsWrongCurrentPassword() {
        var passwordEncoder = new BCryptPasswordEncoder(4);
        var authService = new AuthService(userRepository, passwordEncoder, tokenService);
        user.getCredentials().setPasswordHash(passwordEncoder.encode("correct-password"));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        String oldToken = tokenService.issue(user).accessToken();

        assertEquals(400, assertThrows(ResponseStatusException.class, () -> authService.changePassword(
                user.getId(), new AuthRequests.PasswordChange("wrong", "new-password-strong")
        )).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> authService.changeEmail(
                user.getId(), new AuthRequests.EmailChange("new@example.test", "wrong")
        )).getStatusCode().value());

        var response = authService.changePassword(user.getId(), new AuthRequests.PasswordChange(
                "correct-password", "new-password-strong"
        ));

        assertTrue(passwordEncoder.matches("new-password-strong", user.getCredentials().getPasswordHash()));
        assertNotNull(verificationService.verify(oldToken));
        assertNotNull(verificationService.verify(response.accessToken()));
    }

    @Test
    void passwordLimitIsUtf8BytesNotOnlyCharacters() {
        assertThrows(ResponseStatusException.class, () -> AuthService.validatePassword("short"));
        assertThrows(ResponseStatusException.class, () -> AuthService.validatePassword("я".repeat(37)));
        assertDoesNotThrow(() -> AuthService.validatePassword("я".repeat(36)));
    }
}
