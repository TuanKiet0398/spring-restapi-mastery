package com.spring.springrestwithai.feature.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.company.Company;
import com.spring.springrestwithai.feature.company.CompanyRepository;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.feature.role.RoleRepository;
import com.spring.springrestwithai.feature.user.User.GenderEnum;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UpdateUserRequest;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    UserRepository userRepository;
    @Mock
    CompanyRepository companyRepository;
    @Mock
    RoleRepository roleRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @InjectMocks
    UserServiceImpl service;

    @Test
    @DisplayName("creates a user with hashed password, company and roles")
    void create_valid_hashesPasswordAndLinksRelations() {
        when(userRepository.existsByEmail("a@x.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("HASH");
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company(1L)));
        when(roleRepository.findAllById(Set.of(3L))).thenReturn(List.of(role(3L)));
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.create(createRequest(1L, List.of(3L, 3L)));

        assertEquals("HoiDanIT", result.company().name());
        assertEquals("1700000000000_avatar.png", result.avatar());
        assertEquals(List.of(3L), result.roles().stream().map(r -> r.id()).toList());
        verify(userRepository).save(argThat(user -> "HASH".equals(user.getPassword())));
    }

    @Test
    @DisplayName("creates a user without company when companyId is null")
    void create_noCompany_leavesCompanyNull() {
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
        var result = service.create(createRequest(null, List.of()));
        assertNull(result.company());
        verifyNoInteractions(companyRepository);
    }

    @Test
    @DisplayName("rejects duplicate email on create")
    void create_duplicateEmail_throwsDuplicate() {
        when(userRepository.existsByEmail("a@x.com")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.create(createRequest(null, List.of())));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("rejects missing company on create")
    void create_missingCompany_throwsNotFound() {
        when(companyRepository.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(createRequest(9L, List.of())));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("rejects missing role ids on create")
    void create_missingRole_throwsNotFound() {
        when(roleRepository.findAllById(any())).thenReturn(List.of(role(3L)));
        var ex = assertThrows(ResourceNotFoundException.class,
                () -> service.create(createRequest(null, List.of(3L, 7L))));
        assertTrue(ex.getMessage().contains("7"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("gets a user by id and throws when missing")
    void getById_foundOrMissing() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());
        assertEquals("a@x.com", service.getById(1L).email());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(2L));
    }

    @Test
    @DisplayName("returns one page of users with 1-based meta")
    void getAll_page_returnsMappedPageWithMeta() {
        Pageable pageable = PageRequest.of(0, 10);
        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(user(1L)), pageable, 11));

        var result = service.getAll(pageable);

        assertEquals(1, result.result().size());
        assertEquals(new PageResponse.Meta(1, 10, 2, 11), result.meta());
    }

    @Test
    @DisplayName("keeps password hash when update password is null or blank")
    void update_nullOrBlankPassword_keepsHash() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        service.update(updateRequest(null, null));
        service.update(updateRequest(null, "  "));

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, times(2)).save(argThat(user -> "OLD_HASH".equals(user.getPassword())));
    }

    @Test
    @DisplayName("re-hashes password and changes email when provided")
    void update_newPasswordAndEmail_appliesBoth() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(userRepository.existsByEmailAndIdNot("b@x.com", 1L)).thenReturn(false);
        when(passwordEncoder.encode("newpass123")).thenReturn("NEW_HASH");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.update(updateRequest("b@x.com", "newpass123"));

        assertEquals("b@x.com", result.email());
        verify(userRepository).save(argThat(user -> "NEW_HASH".equals(user.getPassword())));
    }

    @Test
    @DisplayName("update replaces the avatar, and an omitted avatar clears it")
    void update_avatar_replacesOrClears() {
        User existing = user(1L);
        existing.setAvatar("old.png");
        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        var withAvatar = new UpdateUserRequest(1L, "Updated", null, null, 30, "Ha Noi", GenderEnum.FEMALE,
                "new.png", null, List.of());
        assertEquals("new.png", service.update(withAvatar).avatar());
        assertNull(service.update(updateRequest(null, null)).avatar());
    }

    @Test
    @DisplayName("keeping own email on update skips duplicate check")
    void update_sameEmail_skipsDuplicateCheck() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
        service.update(updateRequest("a@x.com", null));
        verify(userRepository, never()).existsByEmailAndIdNot(any(), any());
    }

    @Test
    @DisplayName("rejects email owned by another user on update")
    void update_emailTaken_throwsDuplicate() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(userRepository.existsByEmailAndIdNot("b@x.com", 1L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.update(updateRequest("b@x.com", null)));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("throws when updating a missing user")
    void update_missing_throwsNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(updateRequest(null, null)));
    }

    @Test
    @DisplayName("deletes a user after clearing its roles")
    void delete_found_clearsRolesAndDeletes() {
        User user = user(1L);
        user.setRoles(List.of(role(3L)));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        service.delete(1L);
        assertTrue(user.getRoles().isEmpty());
        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("throws when deleting a missing user")
    void delete_missing_throwsNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L));
    }

    private CreateUserRequest createRequest(Long companyId, List<Long> roleIds) {
        return new CreateUserRequest("Nguyen Van A", "a@x.com", "secret123", 25, "HCMC", GenderEnum.MALE,
                "1700000000000_avatar.png", companyId, roleIds);
    }

    private UpdateUserRequest updateRequest(String email, String password) {
        return new UpdateUserRequest(1L, "Updated", email, password, 30, "Ha Noi", GenderEnum.FEMALE,
                null, null, List.of());
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setName("Nguyen Van A");
        user.setEmail("a@x.com");
        user.setPassword("OLD_HASH");
        return user;
    }

    private Company company(Long id) {
        Company company = new Company();
        company.setId(id);
        company.setName("HoiDanIT");
        return company;
    }

    private Role role(Long id) {
        Role role = new Role();
        role.setId(id);
        role.setName("ADMIN");
        return role;
    }
}
