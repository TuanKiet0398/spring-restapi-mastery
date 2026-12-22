package com.spring.springrestwithai.feature.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.spring.springrestwithai.dto.PageResponse;
import com.spring.springrestwithai.exception.DuplicateResourceException;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.company.Company;
import com.spring.springrestwithai.feature.company.CompanyRepository;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.feature.role.RoleRepository;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UpdateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, CompanyRepository companyRepository,
                           RoleRepository roleRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public PageResponse<UserResponse> getAll(Pageable pageable) {
        return PageResponse.of(userRepository.findAll(pageable).map(UserResponse::fromEntity));
    }

    @Override
    public UserResponse getById(Long id) {
        return UserResponse.fromEntity(findUser(id));
    }

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("User", "email", request.email());
        }
        User user = new User();
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setName(request.name());
        user.setAge(request.age());
        user.setAddress(request.address());
        user.setGender(request.gender());
        user.setAvatar(request.avatar());
        user.setCompany(loadCompany(request.companyId()));
        user.setRoles(loadRoles(request.roleIds()));
        User saved = userRepository.save(user);
        log.info("User created userId={} roleIds={}", saved.getId(), request.roleIds());
        return UserResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public UserResponse update(UpdateUserRequest request) {
        User user = findUser(request.id());
        if (request.email() != null && !request.email().equals(user.getEmail())) {
            if (userRepository.existsByEmailAndIdNot(request.email(), user.getId())) {
                throw new DuplicateResourceException("User", "email", request.email());
            }
            user.setEmail(request.email());
        }
        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        user.setName(request.name());
        user.setAge(request.age());
        user.setAddress(request.address());
        user.setGender(request.gender());
        user.setAvatar(request.avatar());
        user.setCompany(loadCompany(request.companyId()));
        user.setRoles(loadRoles(request.roleIds()));
        log.info("User updated userId={} roleIds={}", user.getId(), request.roleIds());
        return UserResponse.fromEntity(userRepository.save(user));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        User user = findUser(id);
        user.getRoles().clear();
        userRepository.delete(user);
        log.info("User deleted userId={}", id);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }

    private Company loadCompany(Long companyId) {
        if (companyId == null) {
            return null;
        }
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));
    }

    private List<Role> loadRoles(List<Long> roleIds) {
        Set<Long> requestedIds = new LinkedHashSet<>(roleIds);
        Map<Long, Role> rolesById = roleRepository.findAllById(requestedIds).stream()
                .collect(Collectors.toMap(Role::getId, Function.identity()));
        Set<Long> missingIds = new LinkedHashSet<>(requestedIds);
        missingIds.removeAll(rolesById.keySet());
        if (!missingIds.isEmpty()) {
            throw new ResourceNotFoundException("Role", "id", missingIds);
        }
        return requestedIds.stream().map(rolesById::get).toList();
    }
}
