package com.payroll.attendance.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EmployeeAuthContextResponse(
        Long userId,
        String username,
        String role,
        boolean enabled,
        Long employeeId) {
}
