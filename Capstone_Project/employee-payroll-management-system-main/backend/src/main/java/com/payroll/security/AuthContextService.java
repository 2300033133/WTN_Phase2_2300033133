package com.payroll.security;

import com.payroll.entity.Employee;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
@RequiredArgsConstructor
public class AuthContextService {

    @Value("${app.employee-service.internal-token:}")
    private String expectedServiceToken;

    @Value("${app.department-service.internal-token:}")
    private String expectedDepartmentServiceToken;

    @Value("${app.attendance-service.internal-token:}")
    private String expectedAttendanceServiceToken;

    @Transactional(readOnly = true)
    public EmployeeAuthContextResponse getCurrentContext(String suppliedServiceToken) {
        return getCurrentContext(suppliedServiceToken, expectedServiceToken, "EmployeeService");
    }

    @Transactional(readOnly = true)
    public EmployeeAuthContextResponse getCurrentDepartmentContext(String suppliedServiceToken) {
        return getCurrentContext(suppliedServiceToken, expectedDepartmentServiceToken, "DepartmentService");
    }

    @Transactional(readOnly = true)
    public EmployeeAuthContextResponse getCurrentAttendanceContext(String suppliedServiceToken) {
        return getCurrentContext(suppliedServiceToken, expectedAttendanceServiceToken, "AttendanceService");
    }

    private EmployeeAuthContextResponse getCurrentContext(
            String suppliedServiceToken,
            String expectedToken,
            String serviceName) {
        Authentication authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new AccessDeniedException("Authenticated user context is required");
        }
        if (expectedToken == null || expectedToken.isBlank()) {
            throw new IllegalStateException(serviceName + " internal token is not configured");
        }
        if (suppliedServiceToken == null || !MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                suppliedServiceToken.getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("Internal service authorization is required");
        }

        User user = userDetails.getUser();
        Employee employee = user.getEmployee();
        RoleName role = user.getRole();
        return new EmployeeAuthContextResponse(
                user.getId(),
                user.getUsername(),
                role == null ? null : role.name(),
                user.isEnabled(),
                employee == null ? null : employee.getId());
    }
}
