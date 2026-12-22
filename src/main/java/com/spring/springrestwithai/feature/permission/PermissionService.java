package com.spring.springrestwithai.feature.permission;

import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.permission.dto.CreatePermissionRequest;
import com.spring.springrestwithai.feature.permission.dto.PermissionResponse;
import com.spring.springrestwithai.feature.permission.dto.UpdatePermissionRequest;

public interface PermissionService {
    PageResponse<PermissionResponse> getAll(Pageable pageable);

    PermissionResponse getById(Long id);

    PermissionResponse create(CreatePermissionRequest request);

    PermissionResponse update(UpdatePermissionRequest request);

    void delete(Long id);
}
