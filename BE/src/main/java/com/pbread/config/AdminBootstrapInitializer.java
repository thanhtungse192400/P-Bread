package com.pbread.config;

import com.pbread.common.constant.UserRole;
import com.pbread.module.auth.entity.User;
import com.pbread.module.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrapInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-username:}")
    private String adminUsername;

    @Value("${app.bootstrap.admin-password:}")
    private String adminPassword;

    @Value("${app.bootstrap.admin-full-name:Administrator}")
    private String adminFullName;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            return;
        }

        if (!StringUtils.hasText(adminUsername) || !StringUtils.hasText(adminPassword)) {
            log.warn("No ADMIN exists and APP_BOOTSTRAP_ADMIN_USERNAME / APP_BOOTSTRAP_ADMIN_PASSWORD are not set in .env; skipping bootstrap.");
            return;
        }

        User admin = User.builder()
                .username(adminUsername.trim())
                .passwordHash(passwordEncoder.encode(adminPassword))
                .fullName(adminFullName.trim())
                .role(UserRole.ADMIN)
                .active(true)
                .build();

        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account from environment configuration.");
    }
}
