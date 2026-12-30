package com.payroll.department.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String firstName,
        String lastName,
        String email,
        String phone,
        String designation,
        Long departmentId,
        String departmentName,
        LocalDate dateOfJoining,
        BigDecimal basicSalary,
        BigDecimal hra,
        BigDecimal allowances,
        String status,
        String address) {
}
