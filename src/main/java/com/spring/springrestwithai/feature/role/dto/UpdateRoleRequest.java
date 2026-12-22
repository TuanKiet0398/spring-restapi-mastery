package com.spring.springrestwithai.feature.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateRoleRequest(
        @NotNull Long id,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 255) String description,
        @NotNull List<@NotNull Long> permissionIds) {
}
