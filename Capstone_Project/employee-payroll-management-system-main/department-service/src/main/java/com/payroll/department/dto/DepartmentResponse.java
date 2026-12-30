package com.payroll.department.dto;

public record DepartmentResponse(
        Long id,
        String name,
        String description,
        long employeeCount) {
}
