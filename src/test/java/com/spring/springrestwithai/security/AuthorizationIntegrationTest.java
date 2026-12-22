package com.spring.springrestwithai.security;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.feature.role.RoleRepository;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Database-driven authorization through the real filter chain. Logs in twice per test
 * from its own client IP, well under the per-IP auth rate limit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthorizationIntegrationTest {

    private static final String CLIENT_IP = "10.0.0.12";
    private static final String PASSWORD = "password123";
    private static final String PROTECTED_PATH = "/api/v1/permissions";
    private static final String UNMAPPED_PATH = "/api/v1/companies";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Permission permission;
    private Role roleA;
    private Role roleB;
    private User userA;
    private User userB;

    @BeforeEach
    void setUp() {
        // Reuses a row left behind by an aborted earlier run instead of failing on the unique (api_path, method).
        permission = permissionRepository.findByApiPathAndMethod(PROTECTED_PATH, "GET").orElseGet(() -> {
            Permission p = new Permission();
            p.setName("VIEW_PERMISSIONS_IT");
            p.setApiPath(PROTECTED_PATH);
            p.setMethod("GET");
            p.setModule("PERMISSION");
            return permissionRepository.save(p);
        });
        roleA = saveRole(List.of(permission));
        roleB = saveRole(List.of());
        userA = saveUser(roleA);
        userB = saveUser(roleB);
    }

    @AfterEach
    void cleanUp() {
        // Users first (user_role, refresh_tokens), then roles (permission_role), then the permission.
        userRepository.deleteAllById(List.of(userA.getId(), userB.getId()));
        roleRepository.deleteAllById(List.of(roleA.getId(), roleB.getId()));
        permissionRepository.deleteById(permission.getId());
    }

    @Test
    @DisplayName("Role holding the matching permission gets 200")
    void protectedEndpoint_roleWithPermission_returns200() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, bearer(userA)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role without the matching permission gets 403")
    void protectedEndpoint_roleWithoutPermission_returns403() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, bearer(userB)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Request without a token gets 401")
    void protectedEndpoint_noToken_returns401() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Endpoint with no permission row is open to any authenticated user")
    void unmappedEndpoint_anyAuthenticatedUser_returns200() throws Exception {
        mockMvc.perform(get(UNMAPPED_PATH).header(HttpHeaders.AUTHORIZATION, bearer(userA)))
                .andExpect(status().isOk());
        mockMvc.perform(get(UNMAPPED_PATH).header(HttpHeaders.AUTHORIZATION, bearer(userB)))
                .andExpect(status().isOk());
    }

    private Role saveRole(List<Permission> permissions) {
        Role role = new Role();
        role.setName("IT_ROLE_" + UUID.randomUUID());
        role.setPermissions(permissions);
        return roleRepository.save(role);
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setName("Authz User");
        user.setEmail("authz-" + UUID.randomUUID() + "@test.local");
        user.setPassword(passwordEncoder.encode(PASSWORD));
        user.setRoles(List.of(role));
        return userRepository.save(user);
    }

    private String bearer(User user) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.getEmail(), PASSWORD))
                        .with(r -> {
                            r.setRemoteAddr(CLIENT_IP);
                            return r;
                        }))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(body, "$.data.accessToken");
    }
}
