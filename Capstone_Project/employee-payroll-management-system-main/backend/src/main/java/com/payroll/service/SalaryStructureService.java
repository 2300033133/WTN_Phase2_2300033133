package com.payroll.service;

import com.payroll.dto.request.SalaryStructureRequest;
import com.payroll.dto.response.SalaryStructureResponse;
import com.payroll.entity.Employee;
import com.payroll.entity.SalaryStructure;

import java.time.LocalDate;
import java.util.List;

public interface SalaryStructureService {
    SalaryStructureResponse create(SalaryStructureRequest request);
    List<SalaryStructureResponse> getHistory(Long employeeId);
    SalaryStructure getForPayroll(Employee employee, LocalDate payrollEndDate);
    void createInitial(Employee employee);
    void updateFromEmployee(Employee employee);
}
