package com.spring.springrestwithai.feature.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.spring.springrestwithai.config.JwtConfig;
import com.spring.springrestwithai.config.SecurityConfig;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.security.PermissionAuthorizationManager;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.GlobalExceptionHandler;
import com.spring.springrestwithai.feature.auth.dto.TokenResponse;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, PermissionAuthorizationManager.class})
class AuthControllerTest {
    private static final String LOGIN_BODY = "{\"email\":\"admin@example.com\",\"password\":\"123456\"}";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PermissionRepository permissionRepository;
    @MockitoBean
    AuthService authService;

    @Test
    void login_valid_returnsTokensAndSetsHttpOnlyCookie() throws Exception {
        when(authService.login(any(), any())).thenReturn(new TokenResponse("access", "refresh"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("access"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh"))
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=refresh")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/v1/auth")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=259200")));
    }

    @Test
    void login_badCredentials_returns401() throws Exception {
        when(authService.login(any(), any())).thenThrow(new BadCredentialsException("Email hoặc mật khẩu không đúng"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.statusCode").value(401));
    }

    @Test
    void login_missingPassword_returns400() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@example.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_valid_returns201() throws Exception {
        when(authService.register(any())).thenReturn(new UserResponse(5L, "Nguyen Van A", "a@x.com", 25, null,
                null, null, null, List.of(), null, null));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nguyen Van A\",\"email\":\"a@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void register_shortPassword_returns400() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nguyen Van A\",\"email\":\"a@x.com\",\"password\":\"1234567\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        when(authService.register(any())).thenThrow(new DuplicateResourceException("User", "email", "a@x.com"));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Nguyen Van A\",\"email\":\"a@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void refresh_cookieWinsOverBody() throws Exception {
        when(authService.refresh(eq("from-cookie"), any())).thenReturn(new TokenResponse("a", "new"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "from-cookie"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"from-body\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=new")));
    }

    @Test
    void refresh_bodyOnly_usesBody() throws Exception {
        when(authService.refresh(eq("from-body"), any())).thenReturn(new TokenResponse("a", "new"));
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"from-body\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void refresh_noToken_returns401() throws Exception {
        when(authService.refresh(isNull(), any())).thenThrow(new BadCredentialsException("No refresh token provided"));
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_withCookie_revokesAndClearsCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", "rt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out"))
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=;")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        verify(authService).logout("rt", null);
    }

    @Test
    void me_withJwt_returnsCurrentUser() throws Exception {
        when(authService.me("admin@example.com")).thenReturn(new UserResponse(1L, "Super Admin",
                "admin@example.com", 30, null, null, null, new UserResponse.CompanyInfo(1L, "HoiDanIT"),
                List.of(new UserResponse.RoleInfo(1L, "SUPER_ADMIN")), null, null));
        mvc.perform(get("/api/v1/auth/me").with(jwt().jwt(token -> token.subject("admin@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("admin@example.com"))
                .andExpect(jsonPath("$.data.roles[0].name").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void me_withoutToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.statusCode").value(401));
    }
}
