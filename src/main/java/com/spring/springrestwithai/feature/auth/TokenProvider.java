package com.spring.springrestwithai.feature.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.config.JwtProperties;
import com.spring.springrestwithai.feature.auth.dto.ClientInfo;
import com.spring.springrestwithai.feature.auth.dto.TokenResponse;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Issues access tokens (signed JWT) and refresh tokens (opaque random strings).
 * Only the SHA-256 hash of a refresh token is stored.
 */
@Component
public class TokenProvider {

    private static final Logger log = LoggerFactory.getLogger(TokenProvider.class);

    private static final String ROLE_PREFIX = "ROLE_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final UserDetailsService userDetailsService;

    public TokenProvider(JwtEncoder jwtEncoder, JwtProperties jwtProperties,
                         RefreshTokenRepository refreshTokenRepository, UserRepository userRepository,
                         UserDetailsService userDetailsService) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.userDetailsService = userDetailsService;
    }

    /** Creates an access token and a stored refresh token for the user. */
    @Transactional
    public TokenResponse issue(String email, ClientInfo clientInfo) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("User not found"));
        String refreshToken = newRandomToken();
        RefreshToken entity = new RefreshToken();
        entity.setToken(hash(refreshToken));
        entity.setUser(user);
        entity.setExpiresAt(Instant.now().plusSeconds(jwtProperties.refreshTokenExpiration()));
        entity.setDeviceInfo(truncate(clientInfo.deviceInfo(), 255));
        entity.setIpAddress(truncate(clientInfo.ipAddress(), 45));
        refreshTokenRepository.save(entity);
        log.info("Issued tokens for userId={}", user.getId());
        return new TokenResponse(accessToken(user), refreshToken);
    }

    /** Revokes a valid refresh token and issues a new pair (rotation). */
    @Transactional
    public TokenResponse rotate(String refreshToken, ClientInfo clientInfo) {
        String tokenHash = hash(refreshToken);
        // Conditional UPDATE instead of read-then-write: two concurrent refreshes with the same token
        // cannot both succeed, so one refresh token never turns into two valid ones.
        if (refreshTokenRepository.revokeIfUsable(tokenHash, Instant.now()) != 1) {
            log.warn("Refresh rejected: token unknown, revoked, expired or already rotated");
            throw new BadCredentialsException("Refresh token expired or revoked");
        }
        RefreshToken stored = refreshTokenRepository.findByToken(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Refresh token expired or revoked"));
        return issue(stored.getUser().getEmail(), clientInfo);
    }

    /** Revokes one refresh token; unknown tokens are ignored. */
    @Transactional
    public void revoke(String refreshToken) {
        refreshTokenRepository.findByToken(hash(refreshToken)).ifPresent(token -> {
            token.setRevoked(true);
            log.info("Revoked refresh token of userId={}", token.getUser().getId());
        });
    }

    /** Revokes every active refresh token of the user. */
    @Transactional
    public void revokeAll(String email) {
        int revoked = refreshTokenRepository.revokeAllByUserEmail(email);
        log.info("Revoked {} refresh tokens of the current user", revoked);
    }

    private String accessToken(User user) {
        String email = user.getEmail();
        List<String> roles = userDetailsService.loadUserByUsername(email).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith(ROLE_PREFIX))
                .toList();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(email)
                .claim("uid", user.getId())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(jwtProperties.accessTokenExpiration()))
                .claim("roles", roles)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String newRandomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
