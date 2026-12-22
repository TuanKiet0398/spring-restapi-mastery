package com.spring.springrestwithai.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {
    @Mock
    UserRepository userRepository;
    @InjectMocks
    CustomUserDetailsService service;

    @Test
    @DisplayName("maps each DB role to a ROLE_ authority without double-prefixing")
    void loadUserByUsername_withRoles_mapsAuthorities() {
        User user = new User();
        user.setEmail("admin@example.com");
        user.setPassword("HASH");
        user.setRoles(List.of(role("SUPER_ADMIN"), role("ROLE_HR")));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(user));

        var details = service.loadUserByUsername("admin@example.com");

        assertEquals("HASH", details.getPassword());
        assertEquals(List.of("ROLE_SUPER_ADMIN", "ROLE_HR"),
                details.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList().reversed());
    }

    @Test
    @DisplayName("user without roles gets no authorities")
    void loadUserByUsername_noRoles_emptyAuthorities() {
        User user = new User();
        user.setEmail("u@example.com");
        user.setPassword("HASH");
        when(userRepository.findByEmail("u@example.com")).thenReturn(Optional.of(user));
        assertTrue(service.loadUserByUsername("u@example.com").getAuthorities().isEmpty());
    }

    @Test
    @DisplayName("throws when email does not exist")
    void loadUserByUsername_missing_throws() {
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("none@example.com"));
    }

    private Role role(String name) {
        Role role = new Role();
        role.setName(name);
        return role;
    }
}
