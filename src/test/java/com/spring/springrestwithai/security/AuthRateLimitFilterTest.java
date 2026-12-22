package com.spring.springrestwithai.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRateLimitFilterTest {

    private static final int LIMIT = 3;
    // 10 seconds into a minute: 50 seconds remain in the window.
    private static final Instant START = Instant.parse("2026-01-01T00:00:10Z");

    private final MutableClock clock = new MutableClock(START);
    private final AuthRateLimitFilter filter = new AuthRateLimitFilter(LIMIT, clock);

    @Test
    @DisplayName("requests up to the limit reach the chain")
    void doFilter_underLimit_passesThrough() throws Exception {
        for (int i = 0; i < LIMIT; i++) {
            MockFilterChain chain = new MockFilterChain();
            MockHttpServletResponse response = send(request("POST", "/api/v1/auth/login", "10.0.0.1"), chain);

            assertEquals(200, response.getStatus());
            assertNotNull(chain.getRequest());
        }
    }

    @Test
    @DisplayName("request over the limit gets 429, Retry-After and an ApiResponse body without reaching the chain")
    void doFilter_overLimit_returns429WithRetryAfter() throws Exception {
        for (int i = 0; i < LIMIT; i++) {
            send(request("POST", "/api/v1/auth/login", "10.0.0.1"), new MockFilterChain());
        }
        MockFilterChain chain = new MockFilterChain();

        MockHttpServletResponse response = send(request("POST", "/api/v1/auth/login", "10.0.0.1"), chain);

        assertEquals(429, response.getStatus());
        assertEquals("50", response.getHeader("Retry-After"));
        assertNull(chain.getRequest());
        assertTrue(response.getContentAsString().contains("\"statusCode\":429"));
        assertTrue(response.getContentAsString().contains("Too Many Requests"));
    }

    @Test
    @DisplayName("limits are counted per client IP and shared across the limited auth endpoints")
    void doFilter_otherIpOrSharedCounter_countedIndependentlyPerIp() throws Exception {
        send(request("POST", "/api/v1/auth/login", "10.0.0.1"), new MockFilterChain());
        send(request("POST", "/api/v1/auth/register", "10.0.0.1"), new MockFilterChain());
        send(request("POST", "/api/v1/auth/refresh", "10.0.0.1"), new MockFilterChain());

        assertEquals(429, send(request("POST", "/api/v1/auth/login", "10.0.0.1"), new MockFilterChain()).getStatus());
        assertEquals(200, send(request("POST", "/api/v1/auth/login", "10.0.0.2"), new MockFilterChain()).getStatus());
    }

    @Test
    @DisplayName("other paths and non-POST methods are never limited")
    void doFilter_otherPathOrMethod_untouched() throws Exception {
        for (int i = 0; i < LIMIT * 3; i++) {
            assertEquals(200, send(request("POST", "/api/v1/auth/logout", "10.0.0.1"), new MockFilterChain())
                    .getStatus());
            assertEquals(200, send(request("GET", "/api/v1/auth/login", "10.0.0.1"), new MockFilterChain())
                    .getStatus());
            assertEquals(200, send(request("POST", "/api/v1/users", "10.0.0.1"), new MockFilterChain())
                    .getStatus());
        }
        assertEquals(0, filter.trackedClients());
    }

    @Test
    @DisplayName("a new minute window resets the counter and evicts stale entries")
    void doFilter_newWindow_resetsCountAndEvictsStale() throws Exception {
        for (int i = 0; i <= LIMIT; i++) {
            send(request("POST", "/api/v1/auth/login", "10.0.0.1"), new MockFilterChain());
        }
        send(request("POST", "/api/v1/auth/login", "10.0.0.9"), new MockFilterChain());
        assertEquals(2, filter.trackedClients());

        clock.advance(Duration.ofSeconds(50));
        MockHttpServletResponse response = send(request("POST", "/api/v1/auth/login", "10.0.0.1"),
                new MockFilterChain());

        assertEquals(200, response.getStatus());
        assertEquals(1, filter.trackedClients());
    }

    private MockHttpServletResponse send(MockHttpServletRequest request, MockFilterChain chain) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    private static MockHttpServletRequest request(String method, String uri, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr(ip);
        return request;
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
