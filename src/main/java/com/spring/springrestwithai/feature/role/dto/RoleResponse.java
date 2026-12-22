package com.spring.springrestwithai.feature.role.dto;

import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.role.Role;

import java.time.Instant;
import java.util.List;

public record RoleResponse(Long id, String name, String description, List<PermissionResponse> permissions,
                           Instant createdAt, Instant updatedAt) {
    public static RoleResponse fromEntity(Role role) {
        return new RoleResponse(role.getId(), role.getName(), role.getDescription(),
                role.getPermissions().stream().map(PermissionResponse::fromEntity).toList(),
                role.getCreatedAt(), role.getUpdatedAt());
    }

    public record PermissionResponse(Long id, String name, String apiPath, String method, String module) {
        private static PermissionResponse fromEntity(Permission permission) {
            return new PermissionResponse(permission.getId(), permission.getName(), permission.getApiPath(),
                    permission.getMethod(), permission.getModule());
        }
    }
}
