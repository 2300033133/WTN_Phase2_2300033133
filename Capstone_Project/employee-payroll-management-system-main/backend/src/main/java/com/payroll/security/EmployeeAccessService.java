package com.payroll.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class EmployeeAccessService {

    public void assertCanAccess(Long employeeId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to access employee records");
        }

        boolean hasElevatedRole = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_HR"));
        if (hasElevatedRole) {
            return;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof CustomUserDetails userDetails
                && userDetails.getUser().getEmployee() != null
                && employeeId.equals(userDetails.getUser().getEmployee().getId())) {
            return;
        }

        throw new AccessDeniedException("You do not have permission to access this employee's records");
    }
}
