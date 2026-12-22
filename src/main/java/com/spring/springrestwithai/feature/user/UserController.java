package com.spring.springrestwithai.feature.user;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.spring.springrestwithai.dto.ApiResponse;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UpdateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.net.URI;
import java.util.Set;

@RestController
public class UserController {

    private static final String BASE_PATH = "/api/v1/users";

    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "email", "age", "createdAt", "updatedAt");

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/")
    public ResponseEntity<String> getHomePage() {
        return ResponseEntity.ok("Hello World");
    }

    @GetMapping(BASE_PATH)
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Pageable pageable = PageResponse.toPageable(page, size, sort, SORTABLE_FIELDS);
        return ResponseEntity.ok(ApiResponse.success("Fetch all users", userService.getAll(pageable)));
    }

    @GetMapping(BASE_PATH + "/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Fetch user", userService.getById(id)));
    }

    @PostMapping(BASE_PATH)
    public ResponseEntity<ApiResponse<UserResponse>> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userService.create(request);
        return ResponseEntity.created(URI.create(BASE_PATH + "/" + created.id()))
                .body(ApiResponse.created("User created", created));
    }

    @PutMapping(BASE_PATH)
    public ResponseEntity<ApiResponse<UserResponse>> update(@Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success("User updated", userService.update(request)));
    }

    @DeleteMapping(BASE_PATH + "/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        userService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted", null));
    }
}
