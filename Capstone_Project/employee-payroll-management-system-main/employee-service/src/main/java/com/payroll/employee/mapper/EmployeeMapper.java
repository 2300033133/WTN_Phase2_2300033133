package com.payroll.employee.mapper;

import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.EmployeeRecord;
import org.springframework.stereotype.Component;

@Component
public class EmployeeMapper {

    public EmployeeResponse toResponse(EmployeeRecord employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeCode(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getDesignation(),
                employee.getDepartment() == null ? null : employee.getDepartment().getId(),
                employee.getDepartment() == null ? null : employee.getDepartment().getName(),
                employee.getDateOfJoining(),
                employee.getBasicSalary(),
                employee.getHra(),
                employee.getAllowances(),
                employee.getStatus().name(),
                employee.getAddress());
    }
}
