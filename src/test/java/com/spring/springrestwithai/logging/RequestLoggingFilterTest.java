package com.spring.springrestwithai.logging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RequestLoggingFilterTest {
    private final RequestLoggingFilter filter = new RequestLoggingFilter();

    @Test
    @DisplayName("reuses a safe incoming X-Request-Id, exposes it in the MDC during the request and clears it after")
    void doFilter_safeIncomingId_reusedAndCleared() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users");
        request.addHeader("X-Request-Id", "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenInChain = new AtomicReference<>();

        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seenInChain.set(MDC.get("requestId"));
                MDC.put("userId", "7");
            }
        });

        assertEquals("abc-123", response.getHeader("X-Request-Id"));
        assertEquals("abc-123", seenInChain.get());
        assertNull(MDC.get("requestId"));
        assertNull(MDC.get("userId"));
    }

    @Test
    @DisplayName("generates a new id when the header is missing or unsafe (log-injection attempt)")
    void requestId_missingOrUnsafe_generated() {
        assertNotNull(RequestLoggingFilter.requestId(null));
        String injected = "x\nFAKE LOG LINE";
        assertNotEquals(injected, RequestLoggingFilter.requestId(injected));
        assertNotEquals("a".repeat(65), RequestLoggingFilter.requestId("a".repeat(65)));
        assertEquals(36, RequestLoggingFilter.requestId("bad id").length());
    }

    @Test
    @DisplayName("Swagger resources are not access-logged")
    void shouldNotFilter_swagger() {
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/swagger-ui/index.html")));
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/api/v1/users")));
    }
}
