package com.payroll.attendance.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AttendanceAccessService {

    public Long requireCurrentEmployeeId() {
        AttendancePrincipal principal = currentPrincipal();
        if (principal.employeeId() == null) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Current user is not linked to an employee profile");
        }
        return principal.employeeId();
    }

    public void assertCanAccess(Long employeeId) {
        AttendancePrincipal principal = currentPrincipal();
        if ("ADMIN".equals(principal.role()) || "HR".equals(principal.role())) {
            return;
        }
        if ("EMPLOYEE".equals(principal.role()) && employeeId.equals(principal.employeeId())) {
            return;
        }
        throw new AccessDeniedException("You do not have permission to access this employee's records");
    }

    private AttendancePrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AttendancePrincipal principal)) {
            throw new AccessDeniedException("Authentication is required to access employee records");
        }
        return principal;
    }
}
