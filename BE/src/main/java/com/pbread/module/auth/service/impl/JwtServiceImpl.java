package com.pbread.module.auth.service.impl;

import com.pbread.common.constant.ErrorCode;
import com.pbread.common.constant.UserRole;
import com.pbread.config.JwtProperties;
import com.pbread.config.JwtUserPrincipal;
import com.pbread.exception.UnauthorizedException;
import com.pbread.module.auth.entity.User;
import com.pbread.module.auth.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtServiceImpl implements JwtService {

    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLE = "role";

    private final JwtProperties jwtProperties;

    @Override
    public String issueAccessToken(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusMillis(jwtProperties.getAccessExpirationMs());

        return Jwts.builder()
                .subject(user.getId().toString())
                .claim(CLAIM_USERNAME, user.getUsername())
                .claim(CLAIM_ROLE, user.getRole().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey())
                .compact();
    }

    @Override
    public JwtUserPrincipal verifyAccessToken(String rawToken) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(rawToken)
                    .getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            String username = claims.get(CLAIM_USERNAME, String.class);
            String roleName = claims.get(CLAIM_ROLE, String.class);

            if (username == null || roleName == null) {
                throw new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Access token missing required claims");
            }

            return new JwtUserPrincipal(userId, username, UserRole.valueOf(roleName));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Invalid or expired access token");
        }
    }

    @Override
    public long getAccessTokenTtlMs() {
        return jwtProperties.getAccessExpirationMs();
    }

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.getSecret()));
    }
}
