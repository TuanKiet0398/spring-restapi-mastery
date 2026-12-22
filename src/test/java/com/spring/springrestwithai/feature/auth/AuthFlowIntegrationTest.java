package com.spring.springrestwithai.feature.auth;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end auth flow against MySQL. Sends 5 rate-limited POSTs (register, login, 3 refreshes)
 * from its own client IP so it never trips the per-IP auth rate limit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    private static final String CLIENT_IP = "10.0.0.11";
    private static final String PASSWORD = "password123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private Long userId;

    @AfterEach
    void cleanUp() {
        // Refresh tokens go with the user (ON DELETE CASCADE).
        if (userId != null) {
            userRepository.deleteById(userId);
        }
    }

    @Test
    @DisplayName("Register, login, me, refresh rotation and logout work end to end; used tokens are rejected")
    void authFlow_fullLifecycle_rotatesAndRevokesRefreshTokens() throws Exception {
        String email = "flow-" + UUID.randomUUID() + "@test.local";

        String registered = perform(post("/api/v1/auth/register").content("""
                {"name":"Flow User","email":"%s","password":"%s"}
                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(email))
                .andReturn().getResponse().getContentAsString();
        userId = ((Number) JsonPath.read(registered, "$.data.id")).longValue();

        String login = perform(post("/api/v1/auth/login").content("""
                {"email":"%s","password":"%s"}
                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(login, "$.data.accessToken");
        String firstRefresh = JsonPath.read(login, "$.data.refreshToken");

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email));

        String refreshed = refresh(firstRefresh)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String secondRefresh = JsonPath.read(refreshed, "$.data.refreshToken");

        refresh(firstRefresh).andExpect(status().isUnauthorized());

        perform(post("/api/v1/auth/logout").content(refreshBody(secondRefresh)))
                .andExpect(status().isOk());

        refresh(secondRefresh).andExpect(status().isUnauthorized());
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return perform(post("/api/v1/auth/refresh").content(refreshBody(refreshToken)));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).with(r -> {
            r.setRemoteAddr(CLIENT_IP);
            return r;
        }));
    }

    private static String refreshBody(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }
}
