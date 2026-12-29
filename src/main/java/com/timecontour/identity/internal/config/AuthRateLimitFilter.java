package com.timecontour.identity.internal.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Защита с ограниченным числом записей для одного экземпляра приложения. Распределённые ограничения следует применять на прокси.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int LIMIT = 20;
    private static final long WINDOW_MILLIS = 60_000;

    private final Clock clock;
    private final Map<String, Window> windows = new LinkedHashMap<>(128, 0.75f, true);

    public AuthRateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    private static final class Window {

        final long started;
        int count;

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
        if (window == null || now - window.started >= WINDOW_MILLIS) {
            window = new Window(now);
            windows.put(address, window);
        }

        if (windows.size() > 10_000) {
            windows.remove(windows.keySet().iterator().next());
        }

        return ++window.count > LIMIT
            ? Math.max(1, (WINDOW_MILLIS - (now - window.started) + 999) / 1000)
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
     * Проверяет аутентификацию или лимиты запросов перед продолжением цепочки фильтров сервлетов.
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

        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(wait));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":429,\"detail\":\"Слишком много попыток. Попробуйте через минуту.\"}");
    }
}
