package com.payroll.security;

import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    @BeforeEach
    void resetSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void enabledUserCanAuthenticateWithAccessToken() throws Exception {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil, userDetailsService);
        CustomUserDetails userDetails = userDetails(true);
        when(jwtUtil.extractUsername("access-token")).thenReturn(userDetails.getUsername());
        when(jwtUtil.extractTokenType("access-token")).thenReturn("ACCESS");
        when(userDetailsService.loadUserByUsername(userDetails.getUsername())).thenReturn(userDetails);
        when(jwtUtil.isTokenValid("access-token", userDetails)).thenReturn(true);

        filter.doFilterInternal(request(), new MockHttpServletResponse(), new MockFilterChain());

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void disabledUserCannotAuthenticateWithAccessToken() throws Exception {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil, userDetailsService);
        CustomUserDetails userDetails = userDetails(false);
        when(jwtUtil.extractUsername("access-token")).thenReturn(userDetails.getUsername());
        when(jwtUtil.extractTokenType("access-token")).thenReturn("ACCESS");
        when(userDetailsService.loadUserByUsername(userDetails.getUsername())).thenReturn(userDetails);

        filter.doFilterInternal(request(), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(jwtUtil, never()).isTokenValid(anyString(), any());
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");
        return request;
    }

    private CustomUserDetails userDetails(boolean enabled) {
        return new CustomUserDetails(User.builder()
                .id(42L)
                .username("payrolluser")
                .email("payrolluser@example.com")
                .password("encoded-password")
                .role(RoleName.EMPLOYEE)
                .enabled(enabled)
                .build());
    }
}
