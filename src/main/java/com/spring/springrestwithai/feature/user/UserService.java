package com.spring.springrestwithai.feature.user;

import org.springframework.data.domain.Pageable;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UpdateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

public interface UserService {

    PageResponse<UserResponse> getAll(Pageable pageable);

    UserResponse getById(Long id);

    UserResponse create(CreateUserRequest request);

    UserResponse update(UpdateUserRequest request);

    void delete(Long id);
}
