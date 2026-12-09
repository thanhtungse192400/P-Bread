package com.pbread.module.auth.service;

import com.pbread.config.JwtUserPrincipal;
import com.pbread.module.auth.entity.User;

public interface JwtService {

    String issueAccessToken(User user);

    JwtUserPrincipal verifyAccessToken(String rawToken);

    long getAccessTokenTtlMs();
}
