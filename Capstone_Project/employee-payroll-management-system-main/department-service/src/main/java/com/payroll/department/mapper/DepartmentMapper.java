package com.payroll.department.mapper;

import com.payroll.department.dto.DepartmentResponse;
import com.payroll.department.entity.DepartmentRecord;
import org.springframework.stereotype.Component;

@Component
public class DepartmentMapper {

    public DepartmentResponse toResponse(DepartmentRecord department, long employeeCount) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getDescription(),
                employeeCount);
    }
}
