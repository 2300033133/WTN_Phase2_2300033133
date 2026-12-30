package com.payroll.userservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public class InternalServiceAuthenticationFilter extends OncePerRequestFilter {

    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Service-Token";
    public static final String ADMIN_TOKEN_HEADER = "X-User-Admin-Token";

    private final String internalToken;
    private final String adminToken;

    public InternalServiceAuthenticationFilter(String internalToken, String adminToken) {
        this.internalToken = internalToken;
        this.adminToken = adminToken;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (SecurityContextHolder.getContext().getAuthentication() == null
                && matches(internalToken, request.getHeader(INTERNAL_TOKEN_HEADER))) {
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_INTERNAL"));
            if (matches(adminToken, request.getHeader(ADMIN_TOKEN_HEADER))) {
                authorities.add(new SimpleGrantedAuthority("ROLE_USER_ADMIN"));
            }
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(
                            "internal-service", null, authorities));
        }

        filterChain.doFilter(request, response);
    }

    private boolean matches(String configuredToken, String suppliedToken) {
        if (configuredToken == null || configuredToken.isBlank() || suppliedToken == null) {
            return false;
        }
        return MessageDigest.isEqual(
                configuredToken.getBytes(StandardCharsets.UTF_8),
                suppliedToken.getBytes(StandardCharsets.UTF_8));
    }
}
