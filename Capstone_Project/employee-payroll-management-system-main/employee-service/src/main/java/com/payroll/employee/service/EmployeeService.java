package com.payroll.employee.service;

import com.payroll.employee.dto.EmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.dto.PageResponse;
import org.springframework.data.domain.Pageable;

public interface EmployeeService {

    EmployeeResponse addEmployee(EmployeeRequest request);

    EmployeeResponse updateEmployee(Long id, EmployeeRequest request);

    void deleteEmployee(Long id);

    EmployeeResponse getEmployeeById(Long id);

    PageResponse<EmployeeResponse> getAllEmployees(Pageable pageable);

    PageResponse<EmployeeResponse> searchEmployees(String keyword, Pageable pageable);
}
