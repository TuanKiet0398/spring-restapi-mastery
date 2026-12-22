package com.spring.springrestwithai.feature.user.dto;

import com.spring.springrestwithai.feature.company.Company;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.User.GenderEnum;

import java.time.Instant;
import java.util.List;

public record UserResponse(Long id, String name, String email, Integer age, GenderEnum gender, String address,
                           String avatar, CompanyInfo company, List<RoleInfo> roles,
                           Instant createdAt, Instant updatedAt) {

    public static UserResponse fromEntity(User user) {
        Company company = user.getCompany();
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getAge(), user.getGender(),
                user.getAddress(), user.getAvatar(),
                company == null ? null : new CompanyInfo(company.getId(), company.getName()),
                user.getRoles().stream().map(RoleInfo::fromEntity).toList(),
                user.getCreatedAt(), user.getUpdatedAt());
    }

    public record CompanyInfo(Long id, String name) {
    }

    public record RoleInfo(Long id, String name) {
        private static RoleInfo fromEntity(Role role) {
            return new RoleInfo(role.getId(), role.getName());
        }
    }
}
