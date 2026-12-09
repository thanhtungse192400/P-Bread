package com.pbread.config;

import com.pbread.common.constant.ErrorCode;
import com.pbread.common.constant.UserRole;
import com.pbread.exception.UnauthorizedException;
import com.pbread.module.auth.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

public final class SecurityContextHelper {

    private SecurityContextHelper() {
    }

    public static void setAuthentication(JwtUserPrincipal principal, Object details) {
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority(principal.role().asAuthority());
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(authority)
        );
        authentication.setDetails(details);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }

    public static void setAuthenticationFromUser(User user) {
        JwtUserPrincipal principal = new JwtUserPrincipal(user.getId(), user.getUsername(), user.getRole());
        setAuthentication(principal, null);
    }

    public static JwtUserPrincipal getCurrentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException(ErrorCode.UNAUTHORIZED, "No authenticated user in SecurityContext");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtUserPrincipal jwtPrincipal) {
            return jwtPrincipal;
        }
        throw new UnauthorizedException(ErrorCode.UNAUTHORIZED, "Invalid authentication principal in SecurityContext");
    }

    public static UUID getCurrentUserId() {
        return getCurrentPrincipal().userId();
    }

    public static UserRole getCurrentUserRole() {
        return getCurrentPrincipal().role();
    }
}
