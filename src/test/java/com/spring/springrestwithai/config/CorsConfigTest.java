package com.spring.springrestwithai.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorsConfigTest {

    @Test
    @DisplayName("registers the configured origins with credentials, methods, headers and max age on /**")
    void corsConfigurationSource_configuredOrigins_appliedToAllPaths() {
        List<String> origins = List.of("https://app.example.com", "http://localhost:5173");

        CorsConfiguration config = new CorsConfig().corsConfigurationSource(origins)
                .getCorsConfigurations().get("/**");

        assertNotNull(config);
        assertEquals(origins, config.getAllowedOrigins());
        assertEquals(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"), config.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type", "X-Request-Id"), config.getAllowedHeaders());
        assertEquals(List.of("X-Request-Id"), config.getExposedHeaders());
        assertTrue(config.getAllowCredentials());
        assertEquals(3600L, config.getMaxAge());
        assertEquals("https://app.example.com", config.checkOrigin("https://app.example.com"));
        assertNull(config.checkOrigin("https://evil.example.com"));
    }
}
