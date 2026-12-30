package com.payroll.employee.security;

public record EmployeePrincipal(
        Long userId,
        String username,
        String role,
        Long employeeId) {
}
