package com.pbread.module.auth.validation.impl;

import com.pbread.common.constant.ErrorCode;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ForbiddenOperationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.exception.UnauthorizedException;
import com.pbread.module.auth.dto.request.ChangePasswordRequest;
import com.pbread.module.auth.dto.request.CreateUserRequest;
import com.pbread.module.auth.dto.request.LoginRequest;
import com.pbread.module.auth.dto.request.RegisterRequest;
import com.pbread.module.auth.entity.User;
import com.pbread.module.auth.repository.UserRepository;
import com.pbread.module.auth.validation.AuthValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AuthValidationImpl implements AuthValidation {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public User validateLogin(LoginRequest request) {
        String normalizedUsername = request.getUsername().trim();
        User account = userRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> new UnauthorizedException(
                        ErrorCode.INVALID_CREDENTIALS,
                        "Invalid username or password"
                ));

        if (!passwordEncoder.matches(request.getPassword(), account.getPasswordHash())) {
            throw new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "Invalid username or password");
        }

        if (!account.isActive()) {
            throw new ForbiddenOperationException(ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
        }

        return account;
    }

    @Override
    public void validateRegister(RegisterRequest request) {
        ensureUsernameAvailable(request.getUsername());
    }

    @Override
    public void validateCreateUser(CreateUserRequest request) {
        ensureUsernameAvailable(request.getUsername());
    }

    private void ensureUsernameAvailable(String rawUsername) {
        String normalizedUsername = rawUsername.trim();
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new DuplicateResourceException("Username already exists: " + normalizedUsername);
        }
    }

    @Override
    public User validateActiveUser(UUID userId) {
        User account = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!account.isActive()) {
            throw new ForbiddenOperationException(ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
        }
        return account;
    }

    @Override
    public User validateChangePassword(UUID userId, ChangePasswordRequest request) {
        User account = validateActiveUser(userId);

        if (!passwordEncoder.matches(request.getCurrentPassword(), account.getPasswordHash())) {
            throw new BusinessValidationException("Current password is incorrect");
        }

        if (passwordEncoder.matches(request.getNewPassword(), account.getPasswordHash())) {
            throw new BusinessValidationException("New password must differ from current password");
        }

        return account;
    }
}
