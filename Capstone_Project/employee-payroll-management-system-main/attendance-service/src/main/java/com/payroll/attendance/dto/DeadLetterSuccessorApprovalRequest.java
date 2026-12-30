package com.payroll.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeadLetterSuccessorApprovalRequest(
        @NotBlank
        @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        String approvalRequestId,
        @NotBlank
        @Size(max = 255)
        String reason) {
}
