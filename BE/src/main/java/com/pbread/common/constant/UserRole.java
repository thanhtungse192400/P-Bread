package com.pbread.common.constant;

public enum UserRole {
    ADMIN,
    USER;

    public String asAuthority() {
        return "ROLE_" + name();
    }
}
