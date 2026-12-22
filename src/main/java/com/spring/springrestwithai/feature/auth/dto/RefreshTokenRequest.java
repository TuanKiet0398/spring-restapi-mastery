package com.spring.springrestwithai.feature.auth.dto;

/**
 * Body used by mobile clients; browser clients send the refresh_token cookie instead.
 */
public record RefreshTokenRequest(String refreshToken) {
}
