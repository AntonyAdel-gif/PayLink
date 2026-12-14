package com.paylink.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/** OpenAPI description shown at /swagger-ui.html (brief 3.4: at least 20 documented REST endpoints). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI payLinkOpenApi() {
        return new OpenAPI().info(new Info()
                .title("PayLink API")
                .version("v1")
                .description("Bill-payment and digital-wallet backend: wallets, billers, payments, "
                        + "notifications, reconciliation and audit."));
    }
}
