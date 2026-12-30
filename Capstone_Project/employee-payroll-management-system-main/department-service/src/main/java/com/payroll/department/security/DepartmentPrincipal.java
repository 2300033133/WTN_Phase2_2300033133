package com.payroll.department.security;

public record DepartmentPrincipal(
        Long userId,
        String username,
        String role,
        Long employeeId) {
}
