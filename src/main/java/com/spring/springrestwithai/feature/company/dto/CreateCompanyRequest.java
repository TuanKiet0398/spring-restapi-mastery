package com.spring.springrestwithai.feature.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCompanyRequest(
        @NotBlank @Size(max = 255) String name,
        String description,
        @Size(max = 255) String address,
        @Size(max = 255) String logo) {
}
