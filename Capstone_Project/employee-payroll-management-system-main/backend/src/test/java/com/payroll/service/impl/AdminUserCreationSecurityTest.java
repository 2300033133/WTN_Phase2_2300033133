package com.payroll.service.impl;

import com.payroll.dto.request.RegisterRequest;
import com.payroll.entity.RoleName;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.UserRepository;
import com.payroll.security.JwtUtil;
import com.payroll.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.security.test.context.support.WithMockUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AdminUserCreationSecurityTest.TestConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=ThisIsATestSecretKeyForPayrollSystemThatMustBeAtLeast256BitsLong",
        "app.jwt.access-token-expiration-ms=3600000",
        "app.jwt.refresh-token-expiration-ms=604800000"
})
class AdminUserCreationSecurityTest {

    @Autowired
    private AuthService authService;

    @MockBean
    private UserRepository userRepository;

    @Test
    @WithMockUser(roles = "HR")
    void hrCannotCreatePrivilegedUsers() {
        assertThrows(AccessDeniedException.class, () -> authService.createUser(request()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminIsAuthorizedToCreatePrivilegedUsers() {
        when(userRepository.save(any())).thenAnswer(invocation -> {
            var user = invocation.getArgument(0, com.payroll.entity.User.class);
            user.setId(42L);
            return user;
        });

        assertDoesNotThrow(() -> authService.createUser(request()));
        var userCaptor = org.mockito.ArgumentCaptor.forClass(com.payroll.entity.User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals(RoleName.ADMIN, userCaptor.getValue().getRole());
    }

    private RegisterRequest request() {
        return RegisterRequest.builder()
                .username("newadmin")
                .email("newadmin@example.com")
                .password("StrongPass1!")
                .role(RoleName.ADMIN)
                .build();
    }

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        EmployeeRepository employeeRepository() {
            return mock(EmployeeRepository.class);
        }

        @Bean
        AuthenticationManager authenticationManager() {
            return mock(AuthenticationManager.class);
        }

        @Bean
        JwtUtil jwtUtil() {
            return mock(JwtUtil.class);
        }

        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }

        @Bean
        AuthServiceImpl authService(
                UserRepository userRepository,
                EmployeeRepository employeeRepository,
                PasswordEncoder passwordEncoder,
                AuthenticationManager authenticationManager,
                JwtUtil jwtUtil) {
            return new AuthServiceImpl(
                    userRepository, employeeRepository, passwordEncoder, authenticationManager, jwtUtil);
        }
    }
}
