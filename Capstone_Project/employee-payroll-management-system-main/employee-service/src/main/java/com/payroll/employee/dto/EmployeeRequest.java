package com.payroll.employee.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeRequest(
        @NotBlank String employeeCode,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        String phone,
        String designation,
        @NotNull Long departmentId,
        LocalDate dateOfJoining,
        @NotNull @DecimalMin(value = "0.0") BigDecimal basicSalary,
        @DecimalMin(value = "0.0") BigDecimal hra,
        @DecimalMin(value = "0.0") BigDecimal allowances,
        String address) {
}
