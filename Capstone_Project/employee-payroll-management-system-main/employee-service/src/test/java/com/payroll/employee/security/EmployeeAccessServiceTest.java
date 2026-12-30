package com.payroll.employee.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmployeeAccessServiceTest {

    private final EmployeeAccessService accessService = new EmployeeAccessService();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeCanAccessOnlyLinkedEmployeeRecord() {
        authenticate("EMPLOYEE", 17L);
        assertDoesNotThrow(() -> accessService.assertCanAccess(17L));
        assertThrows(AccessDeniedException.class, () -> accessService.assertCanAccess(18L));
    }

    @Test
    void adminAndHrCanAccessOtherEmployeeRecords() {
        authenticate("ADMIN", null);
        assertDoesNotThrow(() -> accessService.assertCanAccess(18L));
        authenticate("HR", null);
        assertDoesNotThrow(() -> accessService.assertCanAccess(18L));
    }

    private void authenticate(String role, Long employeeId) {
        EmployeePrincipal principal = new EmployeePrincipal(2L, "current-user", role, employeeId);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
