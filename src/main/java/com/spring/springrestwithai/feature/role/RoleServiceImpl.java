package com.spring.springrestwithai.feature.role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.permission.Permission;
import com.spring.springrestwithai.feature.permission.PermissionRepository;
import com.spring.springrestwithai.feature.role.dto.CreateRoleRequest;
import com.spring.springrestwithai.feature.role.dto.RoleResponse;
import com.spring.springrestwithai.feature.role.dto.UpdateRoleRequest;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class RoleServiceImpl implements RoleService {
    private static final Logger log = LoggerFactory.getLogger(RoleServiceImpl.class);

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public RoleServiceImpl(RoleRepository roleRepository, PermissionRepository permissionRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    @Override
    public PageResponse<RoleResponse> getAll(Pageable pageable) {
        return PageResponse.of(roleRepository.findAll(pageable).map(RoleResponse::fromEntity));
    }

    @Override
    public RoleResponse getById(Long id) {
        return RoleResponse.fromEntity(findRole(id));
    }

    @Override
    @Transactional
    public RoleResponse create(CreateRoleRequest request) {
        if (roleRepository.existsByName(request.name())) {
            throw new DuplicateResourceException("Role", "name", request.name());
        }
        Role role = new Role();
        apply(role, request.name(), request.description(), loadPermissions(request.permissionIds()));
        Role saved = roleRepository.save(role);
        log.info("Role created roleId={} permissionIds={}", saved.getId(), request.permissionIds());
        return RoleResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public RoleResponse update(UpdateRoleRequest request) {
        Role role = findRole(request.id());
        if (roleRepository.existsByNameAndIdNot(request.name(), role.getId())) {
            throw new DuplicateResourceException("Role", "name", request.name());
        }
        apply(role, request.name(), request.description(), loadPermissions(request.permissionIds()));
        log.info("Role updated roleId={} permissionIds={}", role.getId(), request.permissionIds());
        return RoleResponse.fromEntity(roleRepository.save(role));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        roleRepository.delete(findRole(id));
        log.info("Role deleted roleId={}", id);
    }

    private Role findRole(Long id) {
        return roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", id));
    }

    private List<Permission> loadPermissions(List<Long> permissionIds) {
        List<Permission> permissions = permissionRepository.findAllById(permissionIds);
        Map<Long, Permission> permissionsById = new LinkedHashMap<>();
        permissions.forEach(permission -> permissionsById.put(permission.getId(), permission));

        Set<Long> missingIds = new LinkedHashSet<>(permissionIds);
        missingIds.removeAll(permissionsById.keySet());
        if (!missingIds.isEmpty()) {
            throw new ResourceNotFoundException("Permission", "id", missingIds);
        }

        return permissionIds.stream().distinct().map(permissionsById::get).toList();
    }

    private void apply(Role role, String name, String description, List<Permission> permissions) {
        role.setName(name);
        role.setDescription(description);
        role.setPermissions(permissions);
    }
}
