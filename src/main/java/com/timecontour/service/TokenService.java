package com.timecontour.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.timecontour.dto.AuthResponse;
import com.timecontour.entity.User;
import com.timecontour.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;

@Service
public class TokenService {

    public static final Duration ACCESS_TOKEN_TTL = Duration.ofHours(2);
    public static final String AUDIENCE = "time-contour-api";

    private final SecretKey jwtSecretKey;
    private final UserRepository userRepository;
    private final Clock clock;
    private final String issuer;

    public TokenService(
            SecretKey jwtSecretKey,
            UserRepository userRepository,
            Clock clock,
            @Value("${app.jwt.issuer}") String issuer
    ) {
        this.jwtSecretKey = jwtSecretKey;
        this.userRepository = userRepository;
        this.clock = clock;
        this.issuer = issuer;
    }

    public AuthResponse issue(User user) {
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(ACCESS_TOKEN_TTL);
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

    @Transactional(readOnly = true)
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
            User user = userRepository.findById(userId).orElseThrow(TokenService::invalidToken);

            if (user.getCredentials() == null
                    || roles == null
                    || roles.isEmpty()
                    || !new HashSet<>(roles).equals(user.getRoleNames())) {
                throw invalidToken();
            }

            var authorities = user.getRoleNames().stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
            return UsernamePasswordAuthenticationToken.authenticated(userId, null, authorities);
        } catch (ParseException | JOSEException | IllegalArgumentException ex) {
            throw new BadCredentialsException("Invalid access token", ex);
        }
    }

    private void validateClaims(JWTClaimsSet claims) {
        Instant now = clock.instant();
        if (claims.getIssueTime() == null || claims.getExpirationTime() == null) {
            throw invalidToken();
        }

        Instant issuedAt = claims.getIssueTime().toInstant();
        Instant expiresAt = claims.getExpirationTime().toInstant();
        if (claims.getSubject() == null
                || !issuer.equals(claims.getIssuer())
                || !claims.getAudience().contains(TokenService.AUDIENCE)
                || claims.getJWTID() == null
                || issuedAt.isAfter(now)
                || !now.isBefore(expiresAt)
                || !expiresAt.isAfter(issuedAt)
                || expiresAt.isAfter(issuedAt.plus(TokenService.ACCESS_TOKEN_TTL))
                || (claims.getNotBeforeTime() != null && now.isBefore(claims.getNotBeforeTime().toInstant()))) {
            throw invalidToken();
        }
    }

    private static BadCredentialsException invalidToken() {
        return new BadCredentialsException("Invalid access token");
    }
}
