package com.spring.springrestwithai.feature.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.spring.springrestwithai.feature.auth.dto.ClientInfo;
import com.spring.springrestwithai.feature.auth.dto.LoginRequest;
import com.spring.springrestwithai.feature.auth.dto.RegisterRequest;
import com.spring.springrestwithai.feature.auth.dto.TokenResponse;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.role.RoleRepository;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;
import com.spring.springrestwithai.feature.user.User.GenderEnum;
import com.spring.springrestwithai.feature.user.UserService;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {
    private static final ClientInfo CLIENT = new ClientInfo("JUnit", "127.0.0.1");

    @Mock
    AuthenticationManager authenticationManager;
    @Mock
    TokenProvider tokenProvider;
    @Mock
    UserService userService;
    @Mock
    RoleRepository roleRepository;
    @Mock
    UserRepository userRepository;
    @InjectMocks
    AuthServiceImpl service;

    @Test
    @DisplayName("login authenticates and issues a token pair")
    void login_validCredentials_issuesTokens() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken("a@x.com", null, List.of()));
        when(tokenProvider.issue("a@x.com", CLIENT)).thenReturn(new TokenResponse("access", "refresh"));

        assertEquals("refresh", service.login(new LoginRequest("a@x.com", "secret"), CLIENT).refreshToken());
    }

    @Test
    @DisplayName("login with wrong password throws BadCredentialsException and issues nothing")
    void login_badCredentials_throws() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        assertThrows(BadCredentialsException.class, () -> service.login(new LoginRequest("a@x.com", "x"), CLIENT));
        verifyNoInteractions(tokenProvider);
    }

    @Test
    @DisplayName("register creates the user with the default USER role and no company")
    void register_assignsDefaultRole() {
        Role userRole = new Role();
        userRole.setId(4L);
        when(roleRepository.findFirstByName("USER")).thenReturn(Optional.of(userRole));
        when(userService.create(any())).thenReturn(created());

        service.register(new RegisterRequest("Nguyen Van A", "a@x.com", "password123", 25, GenderEnum.MALE, "HCMC"));

        verify(userService).create(argThat((CreateUserRequest r) ->
                r.roleIds().equals(List.of(4L)) && r.companyId() == null && "password123".equals(r.password())));
    }

    @Test
    @DisplayName("register without a USER role creates the user with no roles")
    void register_noDefaultRole_emptyRoles() {
        when(roleRepository.findFirstByName("USER")).thenReturn(Optional.empty());
        when(userService.create(any())).thenReturn(created());
        service.register(new RegisterRequest("Nguyen Van A", "a@x.com", "password123", null, null, null));
        verify(userService).create(argThat((CreateUserRequest r) -> r.roleIds().isEmpty()));
    }

    @Test
    @DisplayName("refresh without a token throws BadCredentialsException")
    void refresh_missingToken_throws() {
        assertThrows(BadCredentialsException.class, () -> service.refresh(" ", CLIENT));
        verifyNoInteractions(tokenProvider);
    }

    @Test
    @DisplayName("refresh rotates the given token")
    void refresh_validToken_rotates() {
        when(tokenProvider.rotate("old", CLIENT)).thenReturn(new TokenResponse("a", "new"));
        assertEquals("new", service.refresh("old", CLIENT).refreshToken());
    }

    @Test
    @DisplayName("logout revokes the refresh token when one is given")
    void logout_withRefreshToken_revokesIt() {
        service.logout("rt", "a@x.com");
        verify(tokenProvider).revoke("rt");
        verify(tokenProvider, never()).revokeAll(any());
    }

    @Test
    @DisplayName("logout with only an access token revokes all the user's refresh tokens")
    void logout_accessTokenOnly_revokesAll() {
        service.logout(null, "a@x.com");
        verify(tokenProvider).revokeAll("a@x.com");
    }

    @Test
    @DisplayName("logout with nothing does nothing")
    void logout_nothing_noop() {
        service.logout(null, null);
        verifyNoInteractions(tokenProvider);
    }

    @Test
    @DisplayName("me returns the user of the access token without the password")
    void me_found_returnsUser() {
        User user = new User();
        user.setId(1L);
        user.setEmail("a@x.com");
        user.setPassword("HASH");
        when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
        assertEquals("a@x.com", service.me("a@x.com").email());
    }

    @Test
    @DisplayName("me throws when the token's user no longer exists")
    void me_missing_throwsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.me("gone@x.com"));
    }

    private static UserResponse created() {
        return new UserResponse(9L, "Nguyen Van A", "a@x.com", null, null, null, null, null, List.of(), null, null);
    }
}
