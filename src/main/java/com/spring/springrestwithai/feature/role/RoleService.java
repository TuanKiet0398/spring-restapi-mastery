package com.spring.springrestwithai.feature.role;

import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.role.dto.CreateRoleRequest;
import com.spring.springrestwithai.feature.role.dto.RoleResponse;
import com.spring.springrestwithai.feature.role.dto.UpdateRoleRequest;

public interface RoleService {
    PageResponse<RoleResponse> getAll(Pageable pageable);

    RoleResponse getById(Long id);

    RoleResponse create(CreateRoleRequest request);

    RoleResponse update(UpdateRoleRequest request);

    void delete(Long id);
}
