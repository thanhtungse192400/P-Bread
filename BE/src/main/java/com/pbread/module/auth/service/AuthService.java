package com.pbread.module.auth.service;

import com.pbread.module.auth.dto.request.ChangePasswordRequest;
import com.pbread.module.auth.dto.request.CreateUserRequest;
import com.pbread.module.auth.dto.request.LoginRequest;
import com.pbread.module.auth.dto.request.RegisterRequest;
import com.pbread.module.auth.dto.response.AuthResponse;
import com.pbread.module.auth.dto.response.UserResponse;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse createUser(CreateUserRequest request);

    UserResponse getCurrentUser();

    void changePassword(ChangePasswordRequest request);
}
