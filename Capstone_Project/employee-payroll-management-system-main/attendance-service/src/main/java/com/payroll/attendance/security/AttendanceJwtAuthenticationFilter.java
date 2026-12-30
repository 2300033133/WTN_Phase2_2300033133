package com.payroll.attendance.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.exception.AuthContextUnavailableException;
import com.payroll.attendance.exception.InternalServiceAuthenticationException;
import com.payroll.attendance.exception.InvalidBearerTokenException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Component
public class AttendanceJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceJwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String UNAUTHORIZED_MESSAGE =
            "Unauthorized: authentication token is missing or invalid";
    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "HR", "EMPLOYEE");

    private final BackendAuthContextClient authContextClient;
    private final ObjectMapper objectMapper;

    public AttendanceJwtAuthenticationFilter(
            BackendAuthContextClient authContextClient,
            ObjectMapper objectMapper) {
        this.authContextClient = authContextClient;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/actuator/health")
                || path.equals("/api-docs")
                || path.startsWith("/api-docs/")
                || path.equals("/v3/api-docs")
                || path.startsWith("/v3/api-docs/")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/swagger-ui/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorization.startsWith(BEARER_PREFIX) || authorization.length() == BEARER_PREFIX.length()) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
            return;
        }

        try {
            EmployeeAuthContextResponse user = authContextClient.validate(authorization);
            if (!user.enabled()) {
                throw new InvalidBearerTokenException();
            }
            if (user.userId() == null || user.username() == null || user.role() == null) {
                throw new AuthContextUnavailableException();
            }
            if (!ALLOWED_ROLES.contains(user.role())) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "You do not have permission to perform this action");
                return;
            }

            AttendancePrincipal principal = new AttendancePrincipal(
                    user.userId(),
                    user.username(),
                    user.role(),
                    user.employeeId());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (InvalidBearerTokenException exception) {
            SecurityContextHolder.clearContext();
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
        } catch (InternalServiceAuthenticationException exception) {
            SecurityContextHolder.clearContext();
            LOGGER.error("AttendanceService internal authentication is missing or rejected; verify token configuration");
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    exception.getMessage());
        } catch (AuthContextUnavailableException exception) {
            SecurityContextHolder.clearContext();
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Authentication validation service is unavailable");
        }
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(message));
    }
}
