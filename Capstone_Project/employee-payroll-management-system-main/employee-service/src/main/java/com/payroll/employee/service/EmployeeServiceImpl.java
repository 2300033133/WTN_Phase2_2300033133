package com.payroll.employee.service;

import com.payroll.employee.dto.EmployeeChangeEvent;
import com.payroll.employee.dto.EmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.dto.PageResponse;
import com.payroll.employee.entity.DepartmentRecord;
import com.payroll.employee.entity.EmployeeRecord;
import com.payroll.employee.mapper.EmployeeMapper;
import com.payroll.employee.repository.DepartmentRepository;
import com.payroll.employee.repository.EmployeeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeMapper employeeMapper;
    private final EmployeeOutboxService outboxService;

    public EmployeeServiceImpl(
            EmployeeRepository employeeRepository,
            DepartmentRepository departmentRepository,
            EmployeeMapper employeeMapper,
            EmployeeOutboxService outboxService) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.employeeMapper = employeeMapper;
        this.outboxService = outboxService;
    }

    @Override
    @Transactional
    public EmployeeResponse addEmployee(EmployeeRequest request) {
        if (employeeRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee email is already in use");
        }
        if (employeeRepository.existsByEmployeeCode(request.employeeCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee code is already in use");
        }

        DepartmentRecord department = findDepartment(request.departmentId());
        EmployeeRecord employee = new EmployeeRecord();
        copyRequest(employee, request, department);
        employee.setStatus(EmployeeRecord.EmployeeStatus.ACTIVE);

        EmployeeRecord saved = employeeRepository.save(employee);
        outboxService.recordEmployeeChange(saved.getId(), EmployeeChangeEvent.CREATED);
        return employeeMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public EmployeeResponse updateEmployee(Long id, EmployeeRequest request) {
        EmployeeRecord employee = employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));

        employeeRepository.findByEmail(request.email()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee email is already in use");
            }
        });
        employeeRepository.findByEmployeeCode(request.employeeCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee code is already in use");
            }
        });

        copyRequest(employee, request, findDepartment(request.departmentId()));
        EmployeeRecord updated = employeeRepository.save(employee);
        outboxService.recordEmployeeChange(updated.getId(), EmployeeChangeEvent.UPDATED);
        return employeeMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public void deleteEmployee(Long id) {
        EmployeeRecord employee = employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
        employee.setStatus(EmployeeRecord.EmployeeStatus.TERMINATED);
        employeeRepository.save(employee);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(Long id) {
        return employeeRepository.findById(id)
                .map(employeeMapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> getAllEmployees(Pageable pageable) {
        Page<EmployeeResponse> page = employeeRepository.findAll(pageable).map(employeeMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> searchEmployees(String keyword, Pageable pageable) {
        Page<EmployeeResponse> page = employeeRepository.search(keyword, pageable).map(employeeMapper::toResponse);
        return PageResponse.from(page);
    }

    private DepartmentRecord findDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
    }

    private void copyRequest(EmployeeRecord employee, EmployeeRequest request, DepartmentRecord department) {
        employee.setEmployeeCode(request.employeeCode());
        employee.setFirstName(request.firstName());
        employee.setLastName(request.lastName());
        employee.setEmail(request.email());
        employee.setPhone(request.phone());
        employee.setDesignation(request.designation());
        employee.setDepartment(department);
        employee.setDateOfJoining(request.dateOfJoining());
        employee.setBasicSalary(request.basicSalary());
        employee.setHra(request.hra());
        employee.setAllowances(request.allowances());
        employee.setAddress(request.address());
    }
}
