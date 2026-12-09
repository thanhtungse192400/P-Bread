package com.pbread.module.auth.service.impl;

import com.pbread.common.constant.UserRole;
import com.pbread.config.SecurityContextHelper;
import com.pbread.module.auth.dto.request.ChangePasswordRequest;
import com.pbread.module.auth.dto.request.CreateUserRequest;
import com.pbread.module.auth.dto.request.LoginRequest;
import com.pbread.module.auth.dto.request.RegisterRequest;
import com.pbread.module.auth.dto.response.AuthResponse;
import com.pbread.module.auth.dto.response.UserResponse;
import com.pbread.module.auth.entity.User;
import com.pbread.module.auth.mapper.UserMapper;
import com.pbread.module.auth.repository.UserRepository;
import com.pbread.module.auth.service.AuthService;
import com.pbread.module.auth.service.JwtService;
import com.pbread.module.auth.validation.AuthValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String BEARER_TYPE = "Bearer";

    private final AuthValidation authValidation;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AuthResponse register(RegisterRequest request) {
        authValidation.validateRegister(request);

        User newUser = User.builder()
                .username(request.getUsername().trim())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName().trim())
                .role(UserRole.USER)
                .active(true)
                .build();

        User saved = userRepository.save(newUser);
        SecurityContextHelper.setAuthenticationFromUser(saved);
        return buildAuthResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User account = authValidation.validateLogin(request);
        SecurityContextHelper.setAuthenticationFromUser(account);
        return buildAuthResponse(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserResponse createUser(CreateUserRequest request) {
        authValidation.validateCreateUser(request);

        User created = User.builder()
                .username(request.getUsername().trim())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName().trim())
                .role(request.getRole())
                .active(true)
                .build();

        User saved = userRepository.save(created);
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser() {
        UUID currentUserId = SecurityContextHelper.getCurrentUserId();
        User account = authValidation.validateActiveUser(currentUserId);
        return userMapper.toResponse(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordRequest request) {
        UUID currentUserId = SecurityContextHelper.getCurrentUserId();
        User account = authValidation.validateChangePassword(currentUserId, request);
        account.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(account);
    }

    private AuthResponse buildAuthResponse(User account) {
        String accessToken = jwtService.issueAccessToken(account);
        return AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType(BEARER_TYPE)
                .expiresInMs(jwtService.getAccessTokenTtlMs())
                .user(userMapper.toResponse(account))
                .build();
    }
}
