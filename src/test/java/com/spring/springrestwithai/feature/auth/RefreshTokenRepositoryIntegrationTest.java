package com.spring.springrestwithai.feature.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs the repository's update queries on MySQL; each test rolls back, no HTTP involved. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RefreshTokenRepositoryIntegrationTest {

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = saveUser();
    }

    @Test
    @DisplayName("revokeIfUsable revokes a usable token exactly once")
    void revokeIfUsable_usableToken_returnsOneThenZero() {
        String hash = saveToken(user, Instant.now().plusSeconds(3600), false);

        assertEquals(1, refreshTokenRepository.revokeIfUsable(hash, Instant.now()));
        assertEquals(0, refreshTokenRepository.revokeIfUsable(hash, Instant.now()));
    }

    @Test
    @DisplayName("revokeIfUsable does not touch an expired token")
    void revokeIfUsable_expiredToken_returnsZero() {
        String hash = saveToken(user, Instant.now().minusSeconds(3600), false);

        assertEquals(0, refreshTokenRepository.revokeIfUsable(hash, Instant.now()));
    }

    @Test
    @DisplayName("revokeAllByUserEmail revokes only the user's active tokens")
    void revokeAllByUserEmail_mixedTokens_countsOnlyActiveOnes() {
        User other = saveUser();
        saveToken(user, Instant.now().plusSeconds(3600), false);
        saveToken(user, Instant.now().plusSeconds(3600), false);
        saveToken(user, Instant.now().plusSeconds(3600), true);
        saveToken(other, Instant.now().plusSeconds(3600), false);

        assertEquals(2, refreshTokenRepository.revokeAllByUserEmail(user.getEmail()));
        assertEquals(0, refreshTokenRepository.revokeAllByUserEmail(user.getEmail()));
    }

    private User saveUser() {
        User u = new User();
        u.setName("Token User");
        u.setEmail("token-" + UUID.randomUUID() + "@test.local");
        u.setPassword("not-used");
        return userRepository.save(u);
    }

    private String saveToken(User owner, Instant expiresAt, boolean revoked) {
        RefreshToken token = new RefreshToken();
        token.setToken(UUID.randomUUID().toString());
        token.setUser(owner);
        token.setExpiresAt(expiresAt);
        token.setRevoked(revoked);
        refreshTokenRepository.save(token);
        return token.getToken();
    }
}
