package com.pbread.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI pBreadOpenAPI() {
        SecurityScheme jwtBearerScheme = new SecurityScheme()
                .name(BEARER_SCHEME_NAME)
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Dán chuỗi accessToken (không cần gõ chữ Bearer ở đầu)");

        return new OpenAPI()
                .info(new Info()
                        .title("P-Bread Management API")
                        .version("v1")
                        .description("API Quản lý Bán hàng, VietQR & Dòng tiền 3 Quỹ cho P-Bread"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME_NAME, jwtBearerScheme));
    }
}
