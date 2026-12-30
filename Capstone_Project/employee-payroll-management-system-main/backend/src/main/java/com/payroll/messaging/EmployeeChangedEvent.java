package com.payroll.messaging;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record EmployeeChangedEvent(
        @NotNull @Min(1) @Max(1) Integer eventVersion,
        @NotBlank String eventId,
        @NotBlank @Pattern(regexp = "EMPLOYEE_CREATED|EMPLOYEE_UPDATED") String eventType,
        @NotNull @Positive Long employeeId) {

    public static final int VERSION = 1;
    public static final String CREATED = "EMPLOYEE_CREATED";
    public static final String UPDATED = "EMPLOYEE_UPDATED";
}
