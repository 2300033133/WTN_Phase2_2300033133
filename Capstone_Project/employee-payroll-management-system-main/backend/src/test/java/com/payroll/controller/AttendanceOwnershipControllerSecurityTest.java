package com.payroll.controller;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipAudit;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import com.payroll.security.AttendanceOwnershipService;
import com.payroll.security.CustomUserDetails;
import com.payroll.security.CustomUserDetailsService;
import com.payroll.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AttendanceOwnershipController.class)
@Import(AttendanceOwnershipControllerSecurityTest.TestSecurityConfiguration.class)
class AttendanceOwnershipControllerSecurityTest {

    private static final String TRANSITION_PATH =
            "/api/admin/attendance-ownership/transition-to-attendance-service";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AttendanceOwnershipService ownershipService;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void adminCanRequestTransitionWithExpectedEpoch() throws Exception {
        AttendanceOwnershipAudit audit = new AttendanceOwnershipAudit(
                42L,
                "owner-admin",
                AttendanceOwnerMode.LEGACY,
                1L,
                AttendanceOwnerMode.ATTENDANCE_SERVICE,
                2L);
        when(ownershipService.transitionLegacyToAttendanceService(1L)).thenReturn(audit);

        mockMvc.perform(post(TRANSITION_PATH)
                        .with(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedEpoch\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.previousOwner").value("LEGACY"))
                .andExpect(jsonPath("$.data.previousEpoch").value(1))
                .andExpect(jsonPath("$.data.newOwner").value("ATTENDANCE_SERVICE"))
                .andExpect(jsonPath("$.data.newEpoch").value(2));

        verify(ownershipService).transitionLegacyToAttendanceService(1L);
    }

    @Test
    void hrIsForbiddenFromTransitioningOwnership() throws Exception {
        mockMvc.perform(post(TRANSITION_PATH)
                        .with(user("hr-operator").roles("HR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedEpoch\":1}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ownershipService);
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(post(TRANSITION_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedEpoch\":1}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(ownershipService);
    }

    @Test
    void nonPositiveExpectedEpochIsRejectedByRequestValidation() throws Exception {
        mockMvc.perform(post(TRANSITION_PATH)
                        .with(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedEpoch\":0}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(ownershipService);
    }

    private RequestPostProcessor adminAuthentication() {
        User user = User.builder()
                .id(42L)
                .username("owner-admin")
                .password("not-used")
                .role(RoleName.ADMIN)
                .enabled(true)
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        return authentication(authentication);
    }

    @TestConfiguration
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestSecurityConfiguration {

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .exceptionHandling(ex -> ex.authenticationEntryPoint(
                            new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }
}
