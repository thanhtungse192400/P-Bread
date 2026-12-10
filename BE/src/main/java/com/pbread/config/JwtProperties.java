package com.pbread.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    @NotBlank(message = "JWT_SECRET environment variable must be configured")
    private String secret;

    @Min(value = 60000, message = "JWT_ACCESS_EXPIRATION_MS must be at least 60000 ms")
    private long accessExpirationMs = 86_400_000L;
}
