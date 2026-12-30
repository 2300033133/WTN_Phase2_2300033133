package com.payroll.security;

public record EmployeeAuthContextResponse(
        Long userId,
        String username,
        String role,
        boolean enabled,
        Long employeeId) {
}
