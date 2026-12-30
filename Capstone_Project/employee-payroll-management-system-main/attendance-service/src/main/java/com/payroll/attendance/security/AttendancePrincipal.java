package com.payroll.attendance.security;

public record AttendancePrincipal(
        Long userId,
        String username,
        String role,
        Long employeeId) {
}
