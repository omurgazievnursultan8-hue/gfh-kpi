package com.gfh.kpi.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI gfhOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ГФХ KPI API")
                .version("v1")
                .description("Module 1 — Auth, User Management, Org Structure"));
    }
}
