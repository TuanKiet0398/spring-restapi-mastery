package com.spring.springrestwithai.feature.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import com.spring.springrestwithai.feature.auth.dto.ClientInfo;
import com.spring.springrestwithai.feature.auth.dto.LoginRequest;
import com.spring.springrestwithai.feature.auth.dto.RegisterRequest;
import com.spring.springrestwithai.feature.auth.dto.TokenResponse;
import com.spring.springrestwithai.feature.role.Role;
import com.spring.springrestwithai.exception.ResourceNotFoundException;
import com.spring.springrestwithai.feature.role.RoleRepository;
import com.spring.springrestwithai.feature.user.User;
import com.spring.springrestwithai.feature.user.UserRepository;
import com.spring.springrestwithai.feature.user.UserService;
import com.spring.springrestwithai.feature.user.dto.CreateUserRequest;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

import java.util.List;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    static final String DEFAULT_ROLE = "USER";

    private final AuthenticationManager authenticationManager;
    private final TokenProvider tokenProvider;
    private final UserService userService;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;

    public AuthServiceImpl(AuthenticationManager authenticationManager, TokenProvider tokenProvider,
                           UserService userService, RoleRepository roleRepository, UserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.userService = userService;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
    }

    @Override
    public TokenResponse login(LoginRequest request, ClientInfo clientInfo) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (BadCredentialsException ex) {
            log.warn("Login failed: bad credentials");
            throw new BadCredentialsException("Email hoặc mật khẩu không đúng", ex);
        }
        return tokenProvider.issue(authentication.getName(), clientInfo);
    }

    @Override
    public UserResponse register(RegisterRequest request) {
        List<Long> roleIds = roleRepository.findFirstByName(DEFAULT_ROLE).map(Role::getId).stream().toList();
        UserResponse created = userService.create(new CreateUserRequest(request.name(), request.email(),
                request.password(), request.age(), request.address(), request.gender(), null, null, roleIds));
        log.info("User registered userId={}", created.id());
        return created;
    }

    @Override
    public TokenResponse refresh(String refreshToken, ClientInfo clientInfo) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new BadCredentialsException("No refresh token provided");
        }
        return tokenProvider.rotate(refreshToken, clientInfo);
    }

    @Override
    public void logout(String refreshToken, String accessTokenEmail) {
        if (StringUtils.hasText(refreshToken)) {
            tokenProvider.revoke(refreshToken);
        } else if (StringUtils.hasText(accessTokenEmail)) {
            tokenProvider.revokeAll(accessTokenEmail);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse me(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        return UserResponse.fromEntity(user);
    }
}
