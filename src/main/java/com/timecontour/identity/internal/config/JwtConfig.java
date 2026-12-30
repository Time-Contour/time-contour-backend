package com.timecontour.identity.internal.config;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class JwtConfig {
    private static final int MIN_HS256_SECRET_BYTES = 32;

    private static final int MIN_BCRYPT_STRENGTH = 10;

    private static final int MAX_BCRYPT_STRENGTH = 16;

    /**
     * Создаёт кодировщик паролей учётных записей.
     */
    @Bean
    public PasswordEncoder passwordEncoder(@Value("${app.security.bcrypt-strength}") int bcryptStrength) {
        if (bcryptStrength < MIN_BCRYPT_STRENGTH || bcryptStrength > MAX_BCRYPT_STRENGTH) {
            throw new IllegalArgumentException("BCrypt strength must be between %d and %d".formatted(MIN_BCRYPT_STRENGTH, MAX_BCRYPT_STRENGTH));
        }
        return new BCryptPasswordEncoder(bcryptStrength);
    }

    /**
     * Декодирует настроенный секрет JWT и проверяет минимальную допустимую длину ключа.
     *
     * @param encoded секрет подписи в Base64
     * @return ключ симметричной подписи токенов
     * @throws IllegalStateException если секрет невалиден или слишком короток
     */
    @Bean
    public SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String encoded) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT secret must be Base64 encoded", ex);
        }

        if (bytes.length < MIN_HS256_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret requires at least %d random bytes".formatted(MIN_HS256_SECRET_BYTES));
        }

        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
