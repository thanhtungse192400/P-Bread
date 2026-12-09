package com.pbread.module.auth.dto.response;

import com.pbread.common.constant.UserRole;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class UserResponse {

    private final UUID id;
    private final String username;
    private final String fullName;
    private final UserRole role;
    private final boolean active;
    private final Instant createdAt;
}
