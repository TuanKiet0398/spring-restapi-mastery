package com.spring.springrestwithai.feature.role;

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
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.dto.CreateRoleRequest;
import com.spring.springrestwithai.feature.role.dto.UpdateRoleRequest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {
    @Mock
    RoleRepository roleRepository;
    @Mock
    PermissionRepository permissionRepository;
    @InjectMocks
    RoleServiceImpl service;

    @Test
    @DisplayName("creates a role with its permissions when the name is free")
    void create_uniqueName_savesRole() {
        when(roleRepository.existsByName("HR")).thenReturn(false);
        when(permissionRepository.findAllById(List.of(1L))).thenReturn(List.of(permission(1L)));
        when(roleRepository.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.create(new CreateRoleRequest("HR", "Human resources", List.of(1L)));

        assertEquals("HR", result.name());
        assertEquals(List.of(1L), result.permissions().stream().map(p -> p.id()).toList());
    }

    @Test
    @DisplayName("rejects creating a role whose name already exists")
    void create_duplicateName_throwsDuplicate() {
        when(roleRepository.existsByName("HR")).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> service.create(new CreateRoleRequest("HR", null, List.of())));
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("updates a role when the new name is not used by another role")
    void update_uniqueName_savesRole() {
        when(roleRepository.findById(3L)).thenReturn(Optional.of(role(3L, "HR")));
        when(roleRepository.existsByNameAndIdNot("HR Team", 3L)).thenReturn(false);
        when(roleRepository.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.update(new UpdateRoleRequest(3L, "HR Team", null, List.of()));

        assertEquals("HR Team", result.name());
    }

    @Test
    @DisplayName("rejects renaming a role to a name owned by another role")
    void update_nameTaken_throwsDuplicate() {
        when(roleRepository.findById(3L)).thenReturn(Optional.of(role(3L, "HR")));
        when(roleRepository.existsByNameAndIdNot("ADMIN", 3L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> service.update(new UpdateRoleRequest(3L, "ADMIN", null, List.of())));
        verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("throws when updating a missing role")
    void update_missing_throwsNotFound() {
        when(roleRepository.findById(3L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.update(new UpdateRoleRequest(3L, "HR", null, List.of())));
    }

    @Test
    @DisplayName("returns one page of roles with 1-based meta")
    void getAll_page_returnsMappedPageWithMeta() {
        Pageable pageable = PageRequest.of(1, 2);
        when(roleRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(role(3L, "HR")), pageable, 3));

        var result = service.getAll(pageable);

        assertEquals("HR", result.result().getFirst().name());
        assertEquals(new PageResponse.Meta(2, 2, 2, 3), result.meta());
    }

    private Role role(Long id, String name) {
        Role role = new Role();
        role.setId(id);
        role.setName(name);
        return role;
    }

    private Permission permission(Long id) {
        Permission permission = new Permission();
        permission.setId(id);
        permission.setName("VIEW_USERS");
        return permission;
    }
}
