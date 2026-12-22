package com.spring.springrestwithai.feature.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import com.spring.springrestwithai.config.JwtProperties;
import com.spring.springrestwithai.feature.auth.dto.ClientInfo;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenProviderTest {
    private static final ClientInfo CLIENT = new ClientInfo("x".repeat(300), "127.0.0.1");

    @Mock
    JwtEncoder jwtEncoder;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    UserDetailsService userDetailsService;
    TokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new TokenProvider(jwtEncoder, new JwtProperties("s", 900, 259200, true),
                refreshTokenRepository, userRepository, userDetailsService);
    }

    @Test
    @DisplayName("issue stores only the hash of a random refresh token and keeps only ROLE_ claims")
    void issue_storesHashAndFiltersRoles() {
        stubAccessToken();
        when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user()));

        var tokens = provider.issue("a@x.com", CLIENT);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertEquals(TokenProvider.hash(tokens.refreshToken()), saved.getValue().getToken());
        assertNotEquals(tokens.refreshToken(), saved.getValue().getToken());
        assertEquals(255, saved.getValue().getDeviceInfo().length());
        assertTrue(saved.getValue().getExpiresAt().isAfter(Instant.now().plusSeconds(259000)));

        ArgumentCaptor<JwtEncoderParameters> params = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(params.capture());
        assertEquals(List.of("ROLE_USER"), params.getValue().getClaims().getClaim("roles"));
        assertEquals(1L, (Long) params.getValue().getClaims().getClaim("uid"));
    }

    @Test
    @DisplayName("each issued refresh token is different")
    void issue_twice_differentTokens() {
        stubAccessToken();
        when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user()));
        assertNotEquals(provider.issue("a@x.com", CLIENT).refreshToken(),
                provider.issue("a@x.com", CLIENT).refreshToken());
    }

    @Test
    @DisplayName("rotate revokes the old token atomically and issues a new one")
    void rotate_validToken_revokesOld() {
        stubAccessToken();
        User user = user();
        when(refreshTokenRepository.revokeIfUsable(eq(TokenProvider.hash("old")), any())).thenReturn(1);
        when(refreshTokenRepository.findByToken(TokenProvider.hash("old")))
                .thenReturn(Optional.of(stored(user, true, Instant.now().plusSeconds(60))));
        when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));

        var tokens = provider.rotate("old", CLIENT);

        assertNotEquals("old", tokens.refreshToken());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("rotate fails when the conditional revoke updates nothing (unknown, revoked, expired or lost race)")
    void rotate_unusableToken_throws() {
        when(refreshTokenRepository.revokeIfUsable(eq(TokenProvider.hash("used")), any())).thenReturn(0);

        assertThrows(BadCredentialsException.class, () -> provider.rotate("used", CLIENT));
        verify(refreshTokenRepository, never()).findByToken(any());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("revoke marks a known token revoked and ignores unknown ones")
    void revoke_knownAndUnknown() {
        RefreshToken stored = stored(user(), false, Instant.now().plusSeconds(60));
        when(refreshTokenRepository.findByToken(TokenProvider.hash("known"))).thenReturn(Optional.of(stored));
        when(refreshTokenRepository.findByToken(TokenProvider.hash("unknown"))).thenReturn(Optional.empty());

        provider.revoke("known");
        provider.revoke("unknown");

        assertTrue(stored.isRevoked());
    }

    private void stubAccessToken() {
        when(userDetailsService.loadUserByUsername("a@x.com")).thenReturn(
                org.springframework.security.core.userdetails.User.withUsername("a@x.com").password("p")
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"),
                                new SimpleGrantedAuthority("FACTOR_PASSWORD")).build());
        when(jwtEncoder.encode(any())).thenReturn(Jwt.withTokenValue("access").header("alg", "HS256")
                .claim("sub", "a@x.com").build());
    }

    private User user() {
        User user = new User();
        user.setId(1L);
        user.setEmail("a@x.com");
        return user;
    }

    private RefreshToken stored(User user, boolean revoked, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setRevoked(revoked);
        token.setExpiresAt(expiresAt);
        return token;
    }
}
