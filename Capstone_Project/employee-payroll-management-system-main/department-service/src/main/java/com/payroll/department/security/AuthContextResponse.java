package com.payroll.department.security;

public record AuthContextResponse(
        Long userId,
        String username,
        String role,
        boolean enabled,
        Long employeeId) {
}
