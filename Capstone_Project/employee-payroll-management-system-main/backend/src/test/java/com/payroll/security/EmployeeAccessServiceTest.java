package com.payroll.security;

import com.payroll.entity.Employee;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class EmployeeAccessServiceTest {

    private final EmployeeAccessService employeeAccessService = new EmployeeAccessService();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeCanAccessOwnRecords() {
        authenticate(RoleName.EMPLOYEE, 12L);

        assertDoesNotThrow(() -> employeeAccessService.assertCanAccess(12L));
    }

    @Test
    void employeeCannotAccessAnotherEmployeesRecords() {
        authenticate(RoleName.EMPLOYEE, 12L);

        assertThrows(AccessDeniedException.class, () -> employeeAccessService.assertCanAccess(13L));
    }

    @Test
    void adminCanAccessAnyEmployeeRecords() {
        authenticate(RoleName.ADMIN, 12L);

        assertDoesNotThrow(() -> employeeAccessService.assertCanAccess(13L));
    }

    @Test
    void hrCanAccessAnyEmployeeRecords() {
        authenticate(RoleName.HR, 12L);

        assertDoesNotThrow(() -> employeeAccessService.assertCanAccess(13L));
    }

    @Test
    void deniesAccessWhenSecurityContextHasNoAuthentication() {
        SecurityContextHolder.clearContext();

        assertThrows(AccessDeniedException.class, () -> employeeAccessService.assertCanAccess(12L));
    }

    @Test
    void deniesAccessForUnauthenticatedUsernamePasswordToken() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("test-user", "test-password"));

        assertThrows(AccessDeniedException.class, () -> employeeAccessService.assertCanAccess(12L));
    }

    @Test
    void deniesEmployeeWithoutLinkedEmployeeEntity() {
        User user = User.builder()
                .username("test-user")
                .role(RoleName.EMPLOYEE)
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        assertThrows(AccessDeniedException.class, () -> employeeAccessService.assertCanAccess(12L));
    }

    private void authenticate(RoleName role, Long employeeId) {
        User user = User.builder()
                .username("test-user")
                .role(role)
                .employee(Employee.builder().id(employeeId).build())
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
