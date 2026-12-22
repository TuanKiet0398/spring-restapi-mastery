package com.spring.springrestwithai.feature.permission;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.permission.dto.CreatePermissionRequest;
import com.spring.springrestwithai.feature.permission.dto.PermissionResponse;
import com.spring.springrestwithai.feature.permission.dto.UpdatePermissionRequest;

@Service
@Transactional(readOnly = true)
public class PermissionServiceImpl implements PermissionService {
    private final PermissionRepository permissionRepository;

    public PermissionServiceImpl(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    public PageResponse<PermissionResponse> getAll(Pageable pageable) {
        return PageResponse.of(permissionRepository.findAll(pageable).map(PermissionResponse::fromEntity));
    }

    @Override
    public PermissionResponse getById(Long id) {
        return PermissionResponse.fromEntity(findById(id));
    }

    @Override
    @Transactional
    public PermissionResponse create(CreatePermissionRequest request) {
        ensureUnique(request.apiPath(), request.method(), null);
        Permission permission = new Permission();
        apply(permission, request.name(), request.apiPath(), request.method(), request.module());
        return PermissionResponse.fromEntity(permissionRepository.save(permission));
    }

    @Override
    @Transactional
    public PermissionResponse update(UpdatePermissionRequest request) {
        Permission permission = findById(request.id());
        ensureUnique(request.apiPath(), request.method(), request.id());
        apply(permission, request.name(), request.apiPath(), request.method(), request.module());
        return PermissionResponse.fromEntity(permissionRepository.save(permission));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        permissionRepository.delete(findById(id));
    }

    private Permission findById(Long id) {
        return permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", id));
    }

    private void ensureUnique(String apiPath, String method, Long excludedId) {
        boolean duplicate = excludedId == null
                ? permissionRepository.existsByApiPathAndMethod(apiPath, method)
                : permissionRepository.existsByApiPathAndMethodAndIdNot(apiPath, method, excludedId);
        if (duplicate) throw new DuplicateResourceException("Permission", "apiPath + method", apiPath + " " + method);
    }

    private void apply(Permission permission, String name, String apiPath, String method, String module) {
        permission.setName(name);
        permission.setApiPath(apiPath);
        permission.setMethod(method);
        permission.setModule(module);
    }
}
