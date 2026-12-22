package com.spring.springrestwithai.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.Role;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionAuthorizationManagerTest {
    @Mock
    PermissionRepository permissionRepository;
    @InjectMocks
    PermissionAuthorizationManager manager;

    @Test
    @DisplayName("allows a role that holds the matching permission, including {id} patterns")
    void authorize_roleHasPermission_granted() {
        when(permissionRepository.findByMethodWithRoles("DELETE"))
                .thenReturn(List.of(permission("/api/v1/users/{id}", "DELETE", "SUPER_ADMIN")));
        assertTrue(granted(user("ROLE_SUPER_ADMIN"), "DELETE", "/api/v1/users/7"));
    }

    @Test
    @DisplayName("denies a role without the matching permission")
    void authorize_roleLacksPermission_denied() {
        when(permissionRepository.findByMethodWithRoles("DELETE"))
                .thenReturn(List.of(permission("/api/v1/users/{id}", "DELETE", "SUPER_ADMIN")));
        assertFalse(granted(user("ROLE_USER"), "DELETE", "/api/v1/users/7"));
    }

    @Test
    @DisplayName("an endpoint with no permission defined only needs authentication")
    void authorize_noMatchingPermission_granted() {
        when(permissionRepository.findByMethodWithRoles("GET"))
                .thenReturn(List.of(permission("/api/v1/users", "GET", "HR")));
        assertTrue(granted(user("ROLE_USER"), "GET", "/api/v1/auth/me"));
    }

    @Test
    @DisplayName("a pattern for the collection does not match an item path")
    void authorize_collectionPatternDoesNotMatchItem() {
        when(permissionRepository.findByMethodWithRoles("GET"))
                .thenReturn(List.of(permission("/api/v1/users", "GET", "HR"),
                        permission("/api/v1/users/{id}", "GET", "USER")));
        assertTrue(granted(user("ROLE_USER"), "GET", "/api/v1/users/3"));
        assertFalse(granted(user("ROLE_USER"), "GET", "/api/v1/users"));
    }

    @Test
    @DisplayName("role names stored with the ROLE_ prefix also match")
    void authorize_prefixedRoleName_granted() {
        when(permissionRepository.findByMethodWithRoles("POST"))
                .thenReturn(List.of(permission("/api/v1/files", "POST", "ROLE_HR")));
        assertTrue(granted(user("ROLE_HR"), "POST", "/api/v1/files"));
    }

    @Test
    @DisplayName("unauthenticated callers are denied")
    void authorize_unauthenticated_denied() {
        assertFalse(manager.authorize(() -> null, context("GET", "/api/v1/users")).isGranted());
        Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        assertFalse(granted(anonymous, "GET", "/api/v1/auth/me"));
    }

    private boolean granted(Authentication auth, String method, String path) {
        return manager.authorize(() -> auth, context(method, path)).isGranted();
    }

    private static Authentication user(String... authorities) {
        TestingAuthenticationToken token = new TestingAuthenticationToken("u@x.com", null, authorities);
        token.setAuthenticated(true);
        return token;
    }

    private static RequestAuthorizationContext context(String method, String path) {
        return new RequestAuthorizationContext(new MockHttpServletRequest(method, path));
    }

    private static Permission permission(String apiPath, String method, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        Permission permission = new Permission();
        permission.setApiPath(apiPath);
        permission.setMethod(method);
        permission.getRoles().add(role);
        return permission;
    }
}
