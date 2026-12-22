package com.spring.springrestwithai.feature.auth.dto;

/**
 * Request metadata stored with a refresh token. Both values are best effort and may be null.
 */
public record ClientInfo(String deviceInfo, String ipAddress) {
}
