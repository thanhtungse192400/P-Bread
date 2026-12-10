package com.pbread;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

// JWT-only auth + scheduled 5-minute QR payment timeout sweeper.
@EnableScheduling
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class PBreadApplication {

    public static void main(String[] args) {
        SpringApplication.run(PBreadApplication.class, args);
    }
}
