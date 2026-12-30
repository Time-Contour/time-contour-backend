package com.timecontour.identity.internal.service.impl;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.timecontour.identity.internal.dto.AuthResponse;
import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.service.TokenService;

import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

@Service
public class TokenServiceImpl implements TokenService {

    private static final String AUDIENCE = "time-contour-api";

    private final SecretKey jwtSecretKey;

    private final Clock clock;

    private final String issuer;

    private final Duration accessTokenTtl;

    /**
     * Настраивает подпись, издателя и положительный срок действия токенов доступа.
     */
    public TokenServiceImpl(
        SecretKey jwtSecretKey,
        Clock clock,
        @Value("${app.jwt.issuer}") String issuer,
        @Value("${app.jwt.access-token-ttl-seconds}") long accessTokenTtlSeconds
    ) {
        this.jwtSecretKey = jwtSecretKey;
        this.clock = clock;
        this.issuer = issuer;
        if (accessTokenTtlSeconds < 1) {
            throw new IllegalArgumentException("Access token TTL must be positive");
        }
        this.accessTokenTtl = Duration.ofSeconds(accessTokenTtlSeconds);
    }

    /**
     * Выдаёт токен аутентификации учётной записи.
     */
    @Override
    public AuthResponse issue(User user) {
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(accessTokenTtl);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject(user.getId().toString())
            .audience(AUDIENCE)
            .issueTime(Date.from(issuedAt))
            .expirationTime(Date.from(expiresAt))
            .jwtID(UUID.randomUUID().toString())
            .claim("roles", new ArrayList<>(user.getRoleNames()))
            .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.HS256)
            .type(JOSEObjectType.JWT)
            .build();
        SignedJWT signedJwt = new SignedJWT(header, claims);

        try {
            signedJwt.sign(new MACSigner(jwtSecretKey));
        } catch (JOSEException ex) {
            throw new IllegalStateException("Could not sign access token", ex);
        }

        return new AuthResponse(signedJwt.serialize(), "Bearer", expiresAt);
    }

    /**
     * Проверяет подпись токена и формирует объект аутентификации.
     */
    @Override
    public UsernamePasswordAuthenticationToken verify(String token) {
        try {
            SignedJWT signedJwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(signedJwt.getHeader().getAlgorithm())
                || !JOSEObjectType.JWT.equals(signedJwt.getHeader().getType())
                || !signedJwt.verify(new MACVerifier(jwtSecretKey))) {
                throw invalidToken();
            }

            JWTClaimsSet claims = signedJwt.getJWTClaimsSet();
            validateClaims(claims);
            UUID userId = UUID.fromString(claims.getSubject());
            List<String> roles = claims.getStringListClaim("roles");
            if (roles == null
                || roles.isEmpty()
                || roles.stream().anyMatch(role -> role == null)) {
                throw invalidToken();
            }

            List<SimpleGrantedAuthority> authorities = roles.stream()
                .map(RoleName::valueOf)
                .distinct()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
            // Возвращаем объект аутентификации с ID пользователя и правами из проверенного JWT.
            return UsernamePasswordAuthenticationToken.authenticated(userId, null, authorities);
        } catch (ParseException | JOSEException | IllegalArgumentException ex) {
            throw new BadCredentialsException("Invalid access token", ex);
        }
    }

    /**
     * Проверяет обязательные поля токена согласно настройкам аутентификации.
     */
    private void validateClaims(JWTClaimsSet claims) {
        Instant now = clock.instant();
        if (claims.getIssueTime() == null || claims.getExpirationTime() == null) {
            throw invalidToken();
        }

        Instant issuedAt = claims.getIssueTime().toInstant();
        Instant expiresAt = claims.getExpirationTime().toInstant();
        if (claims.getSubject() == null
            || !issuer.equals(claims.getIssuer())
            || !claims.getAudience().contains(AUDIENCE)
            || claims.getJWTID() == null
            || issuedAt.isAfter(now)
            || !now.isBefore(expiresAt)
            || !expiresAt.isAfter(issuedAt)
            || expiresAt.isAfter(issuedAt.plus(accessTokenTtl))
            || (claims.getNotBeforeTime() != null && now.isBefore(claims.getNotBeforeTime().toInstant()))) {
            throw invalidToken();
        }
    }

    /**
     * Формирует ошибку аутентификации при недействительном токене.
     */
    private static BadCredentialsException invalidToken() {
        return new BadCredentialsException("Invalid access token");
    }
}
