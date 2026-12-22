package com.spring.springrestwithai.feature.permission;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.spring.springrestwithai.dto.ApiResponse;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.permission.dto.CreatePermissionRequest;
import com.spring.springrestwithai.feature.permission.dto.PermissionResponse;
import com.spring.springrestwithai.feature.permission.dto.UpdatePermissionRequest;

import java.net.URI;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/permissions")
public class PermissionController {
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "apiPath", "method", "module", "createdAt", "updatedAt");

    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PermissionResponse>>> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Pageable pageable = PageResponse.toPageable(page, size, sort, SORTABLE_FIELDS);
        return ResponseEntity.ok(ApiResponse.success("Fetch all permissions", permissionService.getAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PermissionResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Fetch permission", permissionService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PermissionResponse>> create(@Valid @RequestBody CreatePermissionRequest request) {
        PermissionResponse created = permissionService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/permissions/" + created.id()))
                .body(ApiResponse.created("Permission created", created));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<PermissionResponse>> update(@Valid @RequestBody UpdatePermissionRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Permission updated", permissionService.update(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        permissionService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Permission deleted", null));
    }
}
