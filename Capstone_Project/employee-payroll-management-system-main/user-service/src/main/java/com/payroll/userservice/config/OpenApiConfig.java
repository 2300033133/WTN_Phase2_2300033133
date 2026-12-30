package com.payroll.userservice.config;

import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    @Profile("local")
    OpenApiCustomizer localGatewayServerCustomizer() {
        return openApi -> openApi.setServers(List.of(new Server().url("http://localhost:8081")));
    }
}
