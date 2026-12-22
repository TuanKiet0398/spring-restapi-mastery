package com.spring.springrestwithai.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtConfigTest {

    private static final String VALID_SECRET = "0123456789abcdef0123456789abcdef";

    @Test
    @DisplayName("roles claim becomes authorities without an extra prefix and the principal is the email")
    void jwtAuthenticationConverter_rolesClaim_mappedAsIs() {
        JwtConfig config = new JwtConfig(new JwtProperties(VALID_SECRET, 900, 259200, true));
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256")
                .subject("admin@example.com")
                .claim("roles", List.of("ROLE_SUPER_ADMIN", "ROLE_HR"))
                .build();

        var authentication = config.jwtAuthenticationConverter().convert(jwt);

        assertEquals("admin@example.com", authentication.getName());
        // Spring Security also adds a FACTOR_BEARER authority; only the role authorities matter here.
        assertEquals(List.of("ROLE_SUPER_ADMIN", "ROLE_HR"),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                        .filter(authority -> authority.startsWith("ROLE_")).toList());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("missing or blank secret fails fast at startup")
    void constructor_blankSecret_throwsIllegalState(String secret) {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new JwtConfig(new JwtProperties(secret, 900, 259200, true)));

        assertTrue(ex.getMessage().contains("missing"));
    }

    @Test
    @DisplayName("secret shorter than 32 bytes fails fast without leaking the value")
    void constructor_shortSecret_throwsIllegalStateWithoutSecret() {
        String shortSecret = "short-secret-31-bytes-long-xxxx";

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new JwtConfig(new JwtProperties(shortSecret, 900, 259200, true)));

        assertTrue(ex.getMessage().contains("too short"));
        assertFalse(ex.getMessage().contains(shortSecret));
    }

    @Test
    @DisplayName("secret of exactly 32 bytes is accepted and builds encoder and decoder")
    void constructor_32ByteSecret_accepted() {
        JwtConfig config = new JwtConfig(new JwtProperties(VALID_SECRET, 900, 259200, true));

        assertNotNull(config.jwtEncoder());
        assertNotNull(config.jwtDecoder());
    }
}
