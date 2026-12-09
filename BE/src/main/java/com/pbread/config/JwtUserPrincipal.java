package com.pbread.config;

import com.pbread.common.constant.UserRole;

import java.util.UUID;

public record JwtUserPrincipal(
        UUID userId,
        String username,
        UserRole role
) {
}
