package com.payroll.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeadLetterSuccessorRequest(
        @NotBlank
        @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        String requestId,
        @NotBlank
        @Pattern(regexp = "(?i)[0-9a-f]{64}")
        String expectedPayloadSha256,
        @NotBlank
        @Size(max = 255)
        String reason) {
}
