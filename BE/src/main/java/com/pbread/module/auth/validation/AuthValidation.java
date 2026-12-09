package com.pbread.module.auth.validation;

import com.pbread.module.auth.dto.request.ChangePasswordRequest;
import com.pbread.module.auth.dto.request.CreateUserRequest;
import com.pbread.module.auth.dto.request.LoginRequest;
import com.pbread.module.auth.dto.request.RegisterRequest;
import com.pbread.module.auth.entity.User;

import java.util.UUID;

public interface AuthValidation {

    void validateRegister(RegisterRequest request);

    User validateLogin(LoginRequest request);

    void validateCreateUser(CreateUserRequest request);

    User validateActiveUser(UUID userId);

    User validateChangePassword(UUID userId, ChangePasswordRequest request);
}
