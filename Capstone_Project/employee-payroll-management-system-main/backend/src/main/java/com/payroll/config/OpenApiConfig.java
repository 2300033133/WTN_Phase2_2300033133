package com.payroll.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Employee Payroll Management System API",
                version = "1.0.0",
                description = "Enterprise Edition — Authentication, Employee, Department, Attendance, Leave, Payroll, Reports",
                contact = @Contact(name = "Anurag Kumar")
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {

    @Bean
    @Profile("local")
    OpenApiCustomizer localGatewayServerCustomizer() {
        return openApi -> openApi.setServers(List.of(new Server().url("http://localhost:8081")));
    }
}
