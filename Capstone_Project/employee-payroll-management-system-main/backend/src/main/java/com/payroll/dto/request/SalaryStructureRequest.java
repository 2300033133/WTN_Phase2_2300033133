package com.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class SalaryStructureRequest {

    @NotNull
    private Long employeeId;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal basicSalary;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal hra;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal allowances;

    @NotNull
    private LocalDate effectiveFrom;
}
