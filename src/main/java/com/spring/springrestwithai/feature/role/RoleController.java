package com.spring.springrestwithai.feature.role;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.spring.springrestwithai.dto.ApiResponse;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.role.dto.CreateRoleRequest;
import com.spring.springrestwithai.feature.role.dto.RoleResponse;
import com.spring.springrestwithai.feature.role.dto.UpdateRoleRequest;

import java.net.URI;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "createdAt", "updatedAt");

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RoleResponse>>> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Pageable pageable = PageResponse.toPageable(page, size, sort, SORTABLE_FIELDS);
        return ResponseEntity.ok(ApiResponse.success("Fetch all roles", roleService.getAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RoleResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Fetch role", roleService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RoleResponse>> create(@Valid @RequestBody CreateRoleRequest request) {
        RoleResponse created = roleService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/roles/" + created.id()))
                .body(ApiResponse.created("Role created", created));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<RoleResponse>> update(@Valid @RequestBody UpdateRoleRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Role updated", roleService.update(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        roleService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Role deleted", null));
    }
}
