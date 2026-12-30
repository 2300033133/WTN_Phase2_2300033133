package com.payroll.department.service;

import com.payroll.department.dto.DepartmentRequest;
import com.payroll.department.dto.DepartmentResponse;
import com.payroll.department.dto.EmployeeResponse;
import com.payroll.department.dto.PageResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface DepartmentService {

    DepartmentResponse addDepartment(DepartmentRequest request);

    DepartmentResponse updateDepartment(Long id, DepartmentRequest request);

    void deleteDepartment(Long id);

    DepartmentResponse getDepartmentById(Long id);

    List<DepartmentResponse> getAllDepartments();

    PageResponse<EmployeeResponse> getEmployeesByDepartment(Long departmentId, Pageable pageable);
}
