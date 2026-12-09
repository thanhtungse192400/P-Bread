package com.pbread.module.auth.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.module.auth.dto.request.ChangePasswordRequest;
import com.pbread.module.auth.dto.request.CreateUserRequest;
import com.pbread.module.auth.dto.request.LoginRequest;
import com.pbread.module.auth.dto.request.RegisterRequest;
import com.pbread.module.auth.dto.response.AuthResponse;
import com.pbread.module.auth.dto.response.UserResponse;
import com.pbread.module.auth.service.AuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// P-Bread auth endpoints: only HTTP mapping here, all rules live in AuthService/AuthValidation.
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @SecurityRequirements
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(authService.register(body)));
    }

    @PostMapping("/login")
    @SecurityRequirements
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest body) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(body)));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me() {
        return ResponseEntity.ok(ApiResponse.success(authService.getCurrentUser()));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest body) {
        authService.changePassword(body);
        return ResponseEntity.ok(ApiResponse.success("Password updated", null));
    }

    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Valid @RequestBody CreateUserRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(authService.createUser(body)));
    }
}
