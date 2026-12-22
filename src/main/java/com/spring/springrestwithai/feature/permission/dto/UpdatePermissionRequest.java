package com.spring.springrestwithai.feature.permission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdatePermissionRequest(
        @NotNull Long id,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 255) String apiPath,
        @NotBlank @Pattern(regexp = "GET|POST|PUT|PATCH|DELETE", message = "Method must be a valid HTTP method") String method,
        @NotBlank @Size(max = 100) String module) {
}
