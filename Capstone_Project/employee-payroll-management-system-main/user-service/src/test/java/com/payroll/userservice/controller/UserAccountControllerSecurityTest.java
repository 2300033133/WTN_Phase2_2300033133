package com.payroll.userservice.controller;

import com.payroll.userservice.config.InternalServiceAuthenticationFilter;
import com.payroll.userservice.config.OpenApiConfig;
import com.payroll.userservice.config.SecurityConfig;
import com.payroll.userservice.dto.CreateUserAccountRequest;
import com.payroll.userservice.dto.UserAccountResponse;
import com.payroll.userservice.service.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocUIConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserAccountController.class)
@ActiveProfiles("local")
@ImportAutoConfiguration({
        SpringDocConfigProperties.class,
        SpringDocConfiguration.class,
        SpringDocWebMvcConfiguration.class,
        MultipleOpenApiSupportConfiguration.class,
        SpringDocUIConfiguration.class,
        SwaggerConfig.class,
        SwaggerUiConfigProperties.class,
        SwaggerUiConfigParameters.class,
        SwaggerUiOAuthProperties.class
})
@Import({OpenApiConfig.class, SecurityConfig.class, UserAccountControllerSecurityTest.NoUserPasswordConfig.class})
@TestPropertySource(properties = {
        "user-service.security.internal-token=test-internal-token",
        "user-service.security.admin-token=test-admin-token",
        "user-service.account-writes-enabled=false"
})
class UserAccountControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserAccountService userService;

    @TestConfiguration
    static class NoUserPasswordConfig {

        @Bean
        UserDetailsService userDetailsService() {
            return username -> {
                throw new UsernameNotFoundException("UserService has no end-user login");
            };
        }
    }

    @Test
    void lookupRequiresInternalServiceAuthentication() throws Exception {
        mockMvc.perform(get("/internal/users/username/payrolluser"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void swaggerDocumentationIsPublicWhileInternalApiRemainsProtected() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.servers[0].url").value("http://localhost:8081"));
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/internal/users/username/payrolluser"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void gatewayServerCustomizerIsNotRegisteredOutsideLocalProfile() {
        new ApplicationContextRunner()
                .withUserConfiguration(OpenApiConfig.class)
                .withPropertyValues("spring.profiles.active=test")
                .run(context -> assertFalse(context.containsBean("localGatewayServerCustomizer")));
    }

    @Test
    void internalServiceTokenCanUseLookupApi() throws Exception {
        when(userService.findByUsername("payrolluser")).thenReturn(response());

        mockMvc.perform(get("/internal/users/username/payrolluser")
                        .header(InternalServiceAuthenticationFilter.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isOk());

        verify(userService).findByUsername("payrolluser");
    }

    @Test
    void accountCreationRequiresSeparateAdminAuthorization() throws Exception {
        String request = """
                {"username":"newuser","email":"newuser@example.com","password":"StrongPass1!","role":"EMPLOYEE"}
                """;

        mockMvc.perform(post("/internal/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(InternalServiceAuthenticationFilter.INTERNAL_TOKEN_HEADER, "test-internal-token")
                        .content(request))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void internalAndAdminCredentialsAreRequiredToReachAccountCreation() throws Exception {
        when(userService.create(any(CreateUserAccountRequest.class))).thenReturn(response());
        String request = """
                {"username":"newuser","email":"newuser@example.com","password":"StrongPass1!","role":"EMPLOYEE"}
                """;

        mockMvc.perform(post("/internal/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(InternalServiceAuthenticationFilter.INTERNAL_TOKEN_HEADER, "test-internal-token")
                        .header(InternalServiceAuthenticationFilter.ADMIN_TOKEN_HEADER, "test-admin-token")
                        .content(request))
                .andExpect(status().isOk());

        verify(userService).create(any(CreateUserAccountRequest.class));
    }

    private UserAccountResponse response() {
        return new UserAccountResponse(
                42L,
                "payrolluser",
                "payrolluser@example.com",
                "EMPLOYEE",
                true,
                17L,
                LocalDateTime.now(),
                LocalDateTime.now());
    }
}
