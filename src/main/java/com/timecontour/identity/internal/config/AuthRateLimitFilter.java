package com.timecontour.identity.internal.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Защита с ограниченным числом записей для одного экземпляра приложения. Распределённые ограничения следует применять на прокси.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int INITIAL_CACHE_CAPACITY = 128;

    private static final float CACHE_LOAD_FACTOR = 0.75f;

    private final int attemptLimit;

    private final long windowMillis;

    private final int maxAddresses;

    private final Clock clock;

    private final Map<String, Window> windows = new LinkedHashMap<>(INITIAL_CACHE_CAPACITY, CACHE_LOAD_FACTOR, true);

    /**
     * Настраивает ограничитель попыток аутентификации с заданным временным окном и пределом числа адресов.
     */
    public AuthRateLimitFilter(Clock clock, int attemptLimit, long windowMillis, int maxAddresses) {
        if (attemptLimit < 1 || windowMillis < 1 || maxAddresses < 1) {
            throw new IllegalArgumentException("Invalid authentication rate limit settings");
        }
        this.clock = clock;
        this.attemptLimit = attemptLimit;
        this.windowMillis = windowMillis;
        this.maxAddresses = maxAddresses;
    }

    private static final class Window {

        final long started;

        int count;

        /**
         * Создаёт окно учёта попыток с указанным временем начала.
         */
        Window(long started) {
            this.started = started;
        }
    }

    /**
     * Определяет оставшееся время ожидания перед следующей попыткой.
     */
    private synchronized long retryAfter(String address) {
        long now = clock.millis();
        Window window = windows.get(address);
        if (window == null || now - window.started >= windowMillis) {
            window = new Window(now);
            windows.put(address, window);
        }

        if (windows.size() > maxAddresses) {
            windows.remove(windows.keySet().iterator().next());
        }

        return ++window.count > attemptLimit
            ? Math.max(1, Math.ceilDiv(windowMillis - (now - window.started), TimeUnit.SECONDS.toMillis(1)))
            : 0;
    }

    /**
     * Определяет, должен ли запрос обойти данный фильтр.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod())
            || !("/api/v1/auth/login".equals(request.getRequestURI())
            || "/api/v1/auth/register".equals(request.getRequestURI()));
    }

    /**
     * Проверяет лимит попыток аутентификации для адреса клиента, прежде чем передать запрос дальше по цепочке фильтров.
     */
    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {
        long wait = retryAfter(request.getRemoteAddr());
        if (wait == 0) {
            chain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", Long.toString(wait));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":%d,\"detail\":\"Слишком много попыток. Повторите через %d сек.\"}"
            .formatted(HttpStatus.TOO_MANY_REQUESTS.value(), wait));
    }
}
