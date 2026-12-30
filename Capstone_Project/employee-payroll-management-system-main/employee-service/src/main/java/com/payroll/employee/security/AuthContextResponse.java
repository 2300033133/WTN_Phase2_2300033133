package com.payroll.employee.security;

public record AuthContextResponse(
        Long userId,
        String username,
        String role,
        boolean enabled,
        Long employeeId) {
}
