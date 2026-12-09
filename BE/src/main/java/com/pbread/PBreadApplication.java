package com.pbread;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// JWT-only auth: disable Spring's default in-memory user/password.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class PBreadApplication {

    public static void main(String[] args) {
        SpringApplication.run(PBreadApplication.class, args);
    }
}
