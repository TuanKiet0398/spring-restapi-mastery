package com.spring.springrestwithai.feature.auth;

import com.spring.springrestwithai.feature.auth.dto.ClientInfo;
import com.spring.springrestwithai.feature.auth.dto.LoginRequest;
import com.spring.springrestwithai.feature.auth.dto.RegisterRequest;
import com.spring.springrestwithai.feature.auth.dto.TokenResponse;
import com.spring.springrestwithai.feature.user.dto.UserResponse;

public interface AuthService {

    TokenResponse login(LoginRequest request, ClientInfo clientInfo);

    UserResponse register(RegisterRequest request);

    TokenResponse refresh(String refreshToken, ClientInfo clientInfo);

    /**
     * Revokes the given refresh token; without one, revokes all refresh tokens of the
     * user identified by the access token. Does nothing when neither is present.
     */
    void logout(String refreshToken, String accessTokenEmail);

    UserResponse me(String email);
}
