package com.spring.springrestwithai.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import com.spring.springrestwithai.dto.ApiResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Fixed one-minute window per client IP on the unauthenticated auth endpoints (login, register, refresh)
 * to slow down credential stuffing and token brute force. Runs right after RequestLoggingFilter, so a
 * rejected request still gets a request id and an access-log line.
 *
 * ponytail: in-memory and per instance; behind several instances the effective limit multiplies.
 * Move to Redis or Bucket4j with a shared store when the app scales out. Behind a reverse proxy,
 * getRemoteAddr() is the proxy unless server.forward-headers-strategy is configured.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthRateLimitFilter.class);
    private static final long WINDOW_MILLIS = 60_000L;
    private static final Set<String> LIMITED_PATHS = Set.of(
            "/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/auth/refresh");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final int requestsPerMinute;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong lastSweptWindow = new AtomicLong();

    @Autowired
    public AuthRateLimitFilter(@Value("${app.rate-limit.auth-requests-per-minute:20}") int requestsPerMinute) {
        this(requestsPerMinute, Clock.systemUTC());
    }

    AuthRateLimitFilter(int requestsPerMinute, Clock clock) {
        if (requestsPerMinute < 1) {
            throw new IllegalArgumentException("app.rate-limit.auth-requests-per-minute must be >= 1");
        }
        this.requestsPerMinute = requestsPerMinute;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !LIMITED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long now = clock.millis();
        long windowStart = now - Math.floorMod(now, WINDOW_MILLIS);
        evictStaleWindows(windowStart);

        Window window = windows.compute(request.getRemoteAddr(),
                (ip, current) -> current == null || current.start != windowStart ? new Window(windowStart) : current);
        if (window.count.incrementAndGet() <= requestsPerMinute) {
            chain.doFilter(request, response);
            return;
        }

        long retryAfterSeconds = Math.max(1, (windowStart + WINDOW_MILLIS - now + 999) / 1000);
        log.warn("Auth rate limit exceeded on {} (limit {}/min)", request.getRequestURI(), requestsPerMinute);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String message = "Bạn đã gửi quá nhiều yêu cầu, vui lòng thử lại sau";
        response.getWriter().write(JSON.writeValueAsString(
                ApiResponse.ofError(HttpStatus.TOO_MANY_REQUESTS.value(), message, "Too Many Requests")));
    }

    /**
     * Once per window, drop every entry from older windows: memory stays bounded by the number of
     * distinct client IPs seen within a single minute.
     */
    private void evictStaleWindows(long windowStart) {
        if (lastSweptWindow.getAndSet(windowStart) != windowStart) {
            windows.values().removeIf(window -> window.start < windowStart);
        }
    }

    int trackedClients() {
        return windows.size();
    }

    private static final class Window {
        private final long start;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long start) {
            this.start = start;
        }
    }
}
