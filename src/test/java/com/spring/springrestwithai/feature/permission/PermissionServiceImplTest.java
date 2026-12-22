package com.spring.springrestwithai.feature.permission;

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
import com.spring.springrestwithai.feature.permission.dto.CreatePermissionRequest;
import com.spring.springrestwithai.feature.permission.dto.UpdatePermissionRequest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionServiceImplTest {
    @Mock
    PermissionRepository repository;
    @InjectMocks
    PermissionServiceImpl service;

    @Test
    @DisplayName("creates a permission when route and method are unique")
    void create_unique_savesPermission() {
        when(repository.existsByApiPathAndMethod("/api/v1/users", "GET")).thenReturn(false);
        when(repository.save(any(Permission.class))).thenAnswer(call -> call.getArgument(0));
        var result = service.create(new CreatePermissionRequest("VIEW_USERS", "/api/v1/users", "GET", "USER"));
        assertEquals("VIEW_USERS", result.name());
        verify(repository).save(any(Permission.class));
    }

    @Test
    @DisplayName("rejects a duplicate route and method")
    void create_duplicate_throwsConflict() {
        when(repository.existsByApiPathAndMethod("/api/v1/users", "GET")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.create(
                new CreatePermissionRequest("VIEW_USERS", "/api/v1/users", "GET", "USER")));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("gets a permission by id")
    void getById_found_returnsPermission() {
        Permission permission = permission(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(permission));
        assertEquals("VIEW_USERS", service.getById(1L).name());
    }

    @Test
    @DisplayName("throws when permission id does not exist")
    void getById_missing_throwsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(1L));
    }

    @Test
    @DisplayName("returns one page of permissions with 1-based meta")
    void getAll_page_returnsMappedPageWithMeta() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(permission(1L)), pageable, 11));

        var result = service.getAll(pageable);

        assertEquals(1, result.result().size());
        assertEquals(new PageResponse.Meta(1, 10, 2, 11), result.meta());
    }

    @Test
    @DisplayName("updates an existing permission")
    void update_found_updatesPermission() {
        when(repository.findById(1L)).thenReturn(Optional.of(permission(1L)));
        when(repository.existsByApiPathAndMethodAndIdNot("/api/v1/users", "PUT", 1L)).thenReturn(false);
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
        var result = service.update(new UpdatePermissionRequest(1L, "UPDATE_USERS", "/api/v1/users", "PUT", "USER"));
        assertEquals("PUT", result.method());
    }

    @Test
    @DisplayName("rejects update when route and method belong to another permission")
    void update_duplicate_throwsConflict() {
        when(repository.findById(1L)).thenReturn(Optional.of(permission(1L)));
        when(repository.existsByApiPathAndMethodAndIdNot("/api/v1/users", "GET", 1L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.update(
                new UpdatePermissionRequest(1L, "VIEW_USERS", "/api/v1/users", "GET", "USER")));
    }

    @Test
    @DisplayName("throws when updating a missing permission")
    void update_missing_throwsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(
                new UpdatePermissionRequest(1L, "VIEW_USERS", "/api/v1/users", "GET", "USER")));
    }

    @Test
    @DisplayName("deletes an existing permission")
    void delete_found_deletesPermission() {
        Permission permission = permission(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(permission));
        service.delete(1L);
        verify(repository).delete(permission);
    }

    @Test
    @DisplayName("throws when deleting a missing permission")
    void delete_missing_throwsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L));
    }

    private Permission permission(Long id) {
        Permission permission = new Permission();
        permission.setId(id);
        permission.setName("VIEW_USERS");
        permission.setApiPath("/api/v1/users");
        permission.setMethod("GET");
        permission.setModule("USER");
        return permission;
    }
}
