package com.spring.springrestwithai.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Placed inside the security chain right after bearer-token authentication. Adds the caller's user id
 * (the {@code uid} access-token claim, never the email) to the MDC. {@link RequestLoggingFilter} clears it.
 * Not a Spring bean on purpose: as a bean it would also be registered as a servlet filter outside the chain.
 */
public class AuthenticatedUserMdcFilter extends OncePerRequestFilter {

    public static final String MDC_USER_ID = "userId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            Object userId = jwt.getClaim("uid");
            if (userId != null) {
                MDC.put(MDC_USER_ID, userId.toString());
            }
        }
        chain.doFilter(request, response);
    }
}
