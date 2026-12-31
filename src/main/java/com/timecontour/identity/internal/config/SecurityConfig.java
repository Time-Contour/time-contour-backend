package com.timecontour.identity.internal.config;

import com.timecontour.identity.internal.security.JwtAuthenticationFilter;
import com.timecontour.identity.internal.service.TokenService;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Создаёт обработчик ответов на запросы без аутентификации.
     */
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Настраивает фильтры аутентификации и авторизации приложения.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        TokenService tokenService,
        AuthenticationEntryPoint authenticationEntryPoint,
        Clock clock,
        Environment environment,
        @Value("${app.security.auth-rate-limit.attempts}") int attempts,
        @Value("${app.security.auth-rate-limit.window-ms}") long windowMillis,
        @Value("${app.security.auth-rate-limit.max-addresses}") int maxAddresses
    ) throws Exception {
        return http
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(errors -> errors.authenticationEntryPoint(authenticationEntryPoint))
            .addFilterBefore(new AuthRateLimitFilter(clock, attempts, windowMillis, maxAddresses), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(
                new JwtAuthenticationFilter(tokenService, authenticationEntryPoint),
                UsernamePasswordAuthenticationFilter.class
            )
            .authorizeHttpRequests(authorization -> {
                if (environment.matchesProfiles("local & !prod")) {
                    authorization.requestMatchers("/docs", "/docs/**", "/swagger-ui.html", "/swagger-ui/**",
                        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll();
                } else {
                    authorization.requestMatchers("/docs", "/docs/**", "/swagger-ui.html", "/swagger-ui/**",
                        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").denyAll();
                }
                authorization
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/auth/login",
                    "/api/v1/auth/register"
                ).permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .anyRequest().hasAnyRole("USER", "ADMIN");
            })
            .build();
    }

    /**
     * Создаёт конфигурацию CORS с разрешёнными источниками, HTTP-методами и сроком кеширования предварительных запросов.
     */
    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource(
        @Value("${app.cors.allowed-origins:http://localhost:5173}") List<String> allowedOrigins,
        @Value("${app.security.cors-max-age-seconds}") long corsMaxAgeSeconds
    ) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        configuration.setMaxAge(corsMaxAgeSeconds);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
