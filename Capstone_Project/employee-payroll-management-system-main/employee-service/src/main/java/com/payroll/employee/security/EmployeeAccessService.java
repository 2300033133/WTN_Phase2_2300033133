package com.payroll.employee.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class EmployeeAccessService {

    public void assertCanAccess(Long employeeId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof EmployeePrincipal principal)) {
            throw new AccessDeniedException("Authentication is required to access employee records");
        }

        boolean elevated = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_HR"));
        if (!elevated && (principal.employeeId() == null || !employeeId.equals(principal.employeeId()))) {
            throw new AccessDeniedException("You do not have permission to access this employee's records");
        }
    }
}
