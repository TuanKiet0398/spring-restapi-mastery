package com.spring.springrestwithai.feature.auth;

import com.spring.springrestwithai.feature.auth.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import com.spring.springrestwithai.config.JwtProperties;
import com.spring.springrestwithai.dto.ApiResponse;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";
    private static final String COOKIE_PATH = "/api/v1/auth";

    private final AuthService authService;
    private final JwtProperties jwtProperties;

    public AuthController(AuthService authService, JwtProperties jwtProperties) {
        this.authService = authService;
        this.jwtProperties = jwtProperties;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request,
                                                            HttpServletRequest httpRequest) {
        TokenResponse tokens = authService.login(request, clientInfo(httpRequest));
        return withRefreshCookie(tokens, "Login successful");
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("User registered", authService.register(request)));
    }

    /** Takes the refresh token from the cookie first (SPA), then from the body (mobile). */
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<TokenResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String cookieToken,
            @RequestBody(required = false) RefreshTokenRequest body,
            HttpServletRequest httpRequest) {
        TokenResponse tokens = authService.refresh(pickToken(cookieToken, body), clientInfo(httpRequest));
        return withRefreshCookie(tokens, "Token refreshed");
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String cookieToken,
            @RequestBody(required = false) RefreshTokenRequest body,
            @AuthenticationPrincipal Jwt jwt) {
        authService.logout(pickToken(cookieToken, body), jwt == null ? null : jwt.getSubject());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", 0).toString())
                .body(ApiResponse.success("Logged out", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ApiResponse.success(authService.me(jwt.getSubject())));
    }

    private ResponseEntity<ApiResponse<TokenResponse>> withRefreshCookie(TokenResponse tokens, String message) {
        ResponseCookie cookie = refreshCookie(tokens.refreshToken(), jwtProperties.refreshTokenExpiration());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success(message, tokens));
    }

    private ResponseCookie refreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(jwtProperties.cookieSecure())
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(maxAgeSeconds)
                .build();
    }

    private static String pickToken(String cookieToken, RefreshTokenRequest body) {
        if (StringUtils.hasText(cookieToken)) {
            return cookieToken;
        }
        return body == null ? null : body.refreshToken();
    }

    private static ClientInfo clientInfo(HttpServletRequest request) {
        return new ClientInfo(request.getHeader(HttpHeaders.USER_AGENT), request.getRemoteAddr());
    }
}
