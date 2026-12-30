package com.payroll.userservice.dto;

import java.time.LocalDateTime;

public record UserAccountResponse(
        Long userId,
        String username,
        String email,
        String role,
        boolean enabled,
        Long employeeId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
