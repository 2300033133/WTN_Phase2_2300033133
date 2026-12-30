package com.payroll.department.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.department.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Component
public class DepartmentJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "HR", "EMPLOYEE");

    private final BackendAuthContextClient authContextClient;
    private final ObjectMapper objectMapper;

    public DepartmentJwtAuthenticationFilter(
            BackendAuthContextClient authContextClient,
            ObjectMapper objectMapper) {
        this.authContextClient = authContextClient;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")
                || SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            AuthContextResponse context = authContextClient.resolve(token);
            if (!context.enabled()
                    || context.userId() == null
                    || context.username() == null
                    || context.role() == null
                    || !ALLOWED_ROLES.contains(context.role())) {
                filterChain.doFilter(request, response);
                return;
            }

            DepartmentPrincipal principal = new DepartmentPrincipal(
                    context.userId(),
                    context.username(),
                    context.role(),
                    context.employeeId());
            UsernamePasswordAuthenticationToken authentication =
                    UsernamePasswordAuthenticationToken.authenticated(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + context.role())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (BadCredentialsException exception) {
            SecurityContextHolder.clearContext();
        } catch (AuthContextUnavailableException exception) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(),
                    ApiResponse.error("Authentication provider is temporarily unavailable"));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
