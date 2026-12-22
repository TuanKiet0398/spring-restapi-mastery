package com.spring.springrestwithai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Expirations are in seconds. cookieSecure controls the Secure flag on the refresh_token cookie.
 */
@ConfigurationProperties("jwt")
public record JwtProperties(
        String secret,
        long accessTokenExpiration,
        long refreshTokenExpiration,
        boolean cookieSecure) {
}
