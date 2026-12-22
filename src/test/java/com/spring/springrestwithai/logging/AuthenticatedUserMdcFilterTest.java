package com.spring.springrestwithai.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthenticatedUserMdcFilterTest {
    private final AuthenticatedUserMdcFilter filter = new AuthenticatedUserMdcFilter();

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    @DisplayName("puts the uid claim, not the email, into the MDC")
    void doFilter_jwtWithUid_setsUserId() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("admin@example.com").claim("uid", 7L).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertEquals("7", MDC.get("userId"));
    }

    @Test
    @DisplayName("leaves the MDC empty for anonymous requests")
    void doFilter_anonymous_noUserId() throws Exception {
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());
        assertNull(MDC.get("userId"));
    }
}
