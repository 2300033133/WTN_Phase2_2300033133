package com.payroll.security;

import com.payroll.entity.Employee;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthContextServiceTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsOnlyAuthenticatedCallerContextForAuthorizedEmployeeService() {
        AuthContextService service = service("service-secret");
        User user = User.builder()
                .id(12L)
                .username("worker")
                .role(RoleName.EMPLOYEE)
                .enabled(true)
                .employee(Employee.builder().id(34L).build())
                .build();
        authenticate(user);

        EmployeeAuthContextResponse context = service.getCurrentContext("service-secret");

        assertEquals(12L, context.userId());
        assertEquals("worker", context.username());
        assertEquals("EMPLOYEE", context.role());
        assertEquals(34L, context.employeeId());
        org.junit.jupiter.api.Assertions.assertTrue(context.enabled());
    }

    @Test
    void rejectsWrongInternalToken() {
        AuthContextService service = service("service-secret");
        authenticate(User.builder().id(12L).username("worker").role(RoleName.HR).enabled(true).build());

        assertThrows(AccessDeniedException.class, () -> service.getCurrentContext("wrong-token"));
    }

    @Test
    void departmentServiceRequiresItsOwnInternalToken() {
        AuthContextService service = service("employee-secret", "department-secret");
        User user = User.builder().id(12L).username("manager").role(RoleName.HR).enabled(true).build();
        authenticate(user);

        assertThrows(AccessDeniedException.class, () -> service.getCurrentDepartmentContext("employee-secret"));
        EmployeeAuthContextResponse context = service.getCurrentDepartmentContext("department-secret");

        assertEquals(12L, context.userId());
        assertEquals("HR", context.role());
    }

    @Test
    void attendanceServiceRequiresItsOwnInternalToken() {
        AuthContextService service = service("employee-secret", "department-secret", "attendance-secret");
        User user = User.builder().id(17L).username("attendance-user").role(RoleName.EMPLOYEE).enabled(true)
                .employee(Employee.builder().id(29L).build()).build();
        authenticate(user);

        assertThrows(AccessDeniedException.class, () -> service.getCurrentAttendanceContext("department-secret"));
        EmployeeAuthContextResponse context = service.getCurrentAttendanceContext("attendance-secret");

        assertEquals(17L, context.userId());
        assertEquals(29L, context.employeeId());
        assertEquals("EMPLOYEE", context.role());
    }

    private AuthContextService service(String expectedToken) {
        return service(expectedToken, "", "");
    }

    private AuthContextService service(String expectedToken, String expectedDepartmentToken) {
        return service(expectedToken, expectedDepartmentToken, "");
    }

    private AuthContextService service(
            String expectedToken,
            String expectedDepartmentToken,
            String expectedAttendanceToken) {
        AuthContextService service = new AuthContextService();
        ReflectionTestUtils.setField(service, "expectedServiceToken", expectedToken);
        ReflectionTestUtils.setField(service, "expectedDepartmentServiceToken", expectedDepartmentToken);
        ReflectionTestUtils.setField(service, "expectedAttendanceServiceToken", expectedAttendanceToken);
        return service;
    }

    private void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        new CustomUserDetails(user),
                        null,
                        new CustomUserDetails(user).getAuthorities()));
    }
}
