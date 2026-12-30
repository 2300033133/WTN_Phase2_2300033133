package com.payroll.service.impl;

import com.payroll.dto.request.RegisterRequest;
import com.payroll.dto.request.RefreshTokenRequest;
import com.payroll.dto.response.AuthResponse;
import com.payroll.entity.Employee;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import com.payroll.exception.BadRequestException;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.UserRepository;
import com.payroll.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthServiceImplTest {

    @Test
    void publicRegistrationAlwaysCreatesUnlinkedEmployeeEvenIfRequestAsksForAdmin() {
        UserRepository userRepository = mock(UserRepository.class);
        EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        AuthServiceImpl authService = new AuthServiceImpl(
                userRepository,
                employeeRepository,
                passwordEncoder,
                mock(AuthenticationManager.class),
                mock(JwtUtil.class));

        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(42L);
            return user;
        });

        authService.register(RegisterRequest.builder()
                .username("newemployee")
                .email("newemployee@example.com")
                .password("StrongPass1!")
                .role(RoleName.ADMIN)
                .employeeId(999L)
                .build());

        var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals(RoleName.EMPLOYEE, saved.getRole());
        assertTrue(saved.isEnabled());
        assertTrue(passwordEncoder.matches("StrongPass1!", saved.getPassword()));
        assertNull(saved.getEmployee());
        verify(employeeRepository, never()).findById(any());
    }

    @Test
    void authorizedUserCreationUsesRequestedPrivilegedRoleAndEmployeeLink() {
        UserRepository userRepository = mock(UserRepository.class);
        EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        JwtUtil jwtUtil = mock(JwtUtil.class);
        AuthServiceImpl authService = new AuthServiceImpl(
                userRepository,
                employeeRepository,
                passwordEncoder,
                mock(AuthenticationManager.class),
                jwtUtil);
        Employee employee = Employee.builder().id(10L).build();
        when(employeeRepository.findById(10L)).thenReturn(java.util.Optional.of(employee));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(11L);
            return user;
        });

        AuthResponse response = authService.createUser(RegisterRequest.builder()
                .username("hruser")
                .email("hruser@example.com")
                .password("StrongPass1!")
                .role(RoleName.HR)
                .employeeId(10L)
                .build());

        var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals(RoleName.HR, userCaptor.getValue().getRole());
        assertSame(employee, userCaptor.getValue().getEmployee());
        assertEquals(11L, response.getUserId());
    }

    @Test
    void enabledUserCanRefreshTokens() {
        UserRepository userRepository = mock(UserRepository.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        AuthServiceImpl authService = new AuthServiceImpl(
                userRepository,
                mock(EmployeeRepository.class),
                new BCryptPasswordEncoder(),
                mock(AuthenticationManager.class),
                jwtUtil);
        User user = refreshableUser(true);
        when(jwtUtil.extractTokenType("refresh-token")).thenReturn("REFRESH");
        when(jwtUtil.extractUsername("refresh-token")).thenReturn(user.getUsername());
        when(userRepository.findByUsername(user.getUsername())).thenReturn(java.util.Optional.of(user));
        when(jwtUtil.isTokenValid(eq("refresh-token"), any(UserDetails.class))).thenReturn(true);
        when(jwtUtil.generateAccessToken(any(UserDetails.class), eq(user.getId()), eq(user.getRole().name())))
                .thenReturn("new-access-token");
        when(jwtUtil.generateRefreshToken(any(UserDetails.class), eq(user.getId())))
                .thenReturn("new-refresh-token");

        AuthResponse response = authService.refreshToken(
                RefreshTokenRequest.builder().refreshToken("refresh-token").build());

        assertEquals("new-access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());
    }

    @Test
    void disabledUserCannotRefreshTokens() {
        UserRepository userRepository = mock(UserRepository.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        AuthServiceImpl authService = new AuthServiceImpl(
                userRepository,
                mock(EmployeeRepository.class),
                new BCryptPasswordEncoder(),
                mock(AuthenticationManager.class),
                jwtUtil);
        User user = refreshableUser(false);
        when(jwtUtil.extractTokenType("refresh-token")).thenReturn("REFRESH");
        when(jwtUtil.extractUsername("refresh-token")).thenReturn(user.getUsername());
        when(userRepository.findByUsername(user.getUsername())).thenReturn(java.util.Optional.of(user));

        assertThrows(BadRequestException.class, () -> authService.refreshToken(
                RefreshTokenRequest.builder().refreshToken("refresh-token").build()));
        verify(jwtUtil, never()).isTokenValid(anyString(), any(UserDetails.class));
        verify(jwtUtil, never()).generateAccessToken(any(), any(), any());
        verify(jwtUtil, never()).generateRefreshToken(any(), any());
    }

    private User refreshableUser(boolean enabled) {
        return User.builder()
                .id(42L)
                .username("payrolluser")
                .email("payrolluser@example.com")
                .password("encoded-password")
                .role(RoleName.EMPLOYEE)
                .enabled(enabled)
                .build();
    }
}
