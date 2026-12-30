package com.payroll.messaging;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PayrollGeneratedEvent(
        @NotNull @Min(1) @Max(1) Integer eventVersion,
        @NotBlank String eventId,
        @NotBlank @Pattern(regexp = TYPE) String eventType,
        @NotNull @Positive Long payrollId,
        @NotNull @Positive Long employeeId,
        @NotBlank @Email String recipientEmail,
        @NotNull @Min(1) @Max(12) Integer month,
        @NotNull @Positive Integer year,
        @NotNull @DecimalMin("0.00") BigDecimal netSalary) {

    public static final int VERSION = 1;
    public static final String TYPE = "PayrollGenerated";

    public PayrollGeneratedEvent(
            Long payrollId,
            Long employeeId,
            String recipientEmail,
            Integer month,
            Integer year,
            BigDecimal netSalary) {
        this(
                VERSION,
                "payroll-generated-v" + VERSION + "-" + payrollId,
                TYPE,
                payrollId,
                employeeId,
                recipientEmail,
                month,
                year,
                netSalary);
    }
}
