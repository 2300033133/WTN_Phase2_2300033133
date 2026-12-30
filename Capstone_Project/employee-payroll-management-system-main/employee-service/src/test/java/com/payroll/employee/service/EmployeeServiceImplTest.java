package com.payroll.employee.service;

import com.payroll.employee.dto.EmployeeChangeEvent;
import com.payroll.employee.dto.EmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.DepartmentRecord;
import com.payroll.employee.entity.EmployeeRecord;
import com.payroll.employee.mapper.EmployeeMapper;
import com.payroll.employee.repository.DepartmentRepository;
import com.payroll.employee.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeServiceImplTest {

    private EmployeeRepository employeeRepository;
    private DepartmentRepository departmentRepository;
    private EmployeeOutboxService outboxService;
    private DepartmentRecord department;
    private EmployeeServiceImpl service;

    @BeforeEach
    void setUp() {
        employeeRepository = mock(EmployeeRepository.class);
        departmentRepository = mock(DepartmentRepository.class);
        outboxService = mock(EmployeeOutboxService.class);
        department = mock(DepartmentRecord.class);
        when(department.getId()).thenReturn(7L);
        when(department.getName()).thenReturn("Engineering");
        service = new EmployeeServiceImpl(
                employeeRepository,
                departmentRepository,
                new EmployeeMapper(),
                outboxService);
    }

    @Test
    void createStoresEmployeeAndEnqueuesCreationEvent() {
        when(employeeRepository.existsByEmail("employee@example.com")).thenReturn(false);
        when(employeeRepository.existsByEmployeeCode("EMP-1")).thenReturn(false);
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(employeeRepository.save(any(EmployeeRecord.class))).thenAnswer(invocation -> {
            EmployeeRecord employee = invocation.getArgument(0);
            ReflectionTestUtils.setField(employee, "id", 42L);
            return employee;
        });

        EmployeeResponse response = service.addEmployee(request());

        assertEquals(42L, response.id());
        assertEquals("Engineering", response.departmentName());
        assertEquals("ACTIVE", response.status());
        verify(outboxService).recordEmployeeChange(42L, EmployeeChangeEvent.CREATED);
    }

    @Test
    void updatePreservesIdAndEnqueuesSalaryRelevantUpdateEvent() {
        EmployeeRecord employee = existingEmployee();
        when(employeeRepository.findById(42L)).thenReturn(Optional.of(employee));
        when(employeeRepository.findByEmail("employee@example.com")).thenReturn(Optional.of(employee));
        when(employeeRepository.findByEmployeeCode("EMP-1")).thenReturn(Optional.of(employee));
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(employeeRepository.save(employee)).thenReturn(employee);

        EmployeeResponse response = service.updateEmployee(42L, request());

        assertEquals(42L, response.id());
        assertEquals(new BigDecimal("5100.00"), response.basicSalary());
        verify(outboxService).recordEmployeeChange(42L, EmployeeChangeEvent.UPDATED);
    }

    @Test
    void deleteSoftTerminatesEmployeeWithoutDeletingRecord() {
        EmployeeRecord employee = existingEmployee();
        when(employeeRepository.findById(42L)).thenReturn(Optional.of(employee));
        when(employeeRepository.save(employee)).thenReturn(employee);

        service.deleteEmployee(42L);

        assertEquals(EmployeeRecord.EmployeeStatus.TERMINATED, employee.getStatus());
        verify(employeeRepository, never()).delete(any(EmployeeRecord.class));
        verify(outboxService, never()).recordEmployeeChange(any(), any());
    }

    private EmployeeRequest request() {
        return new EmployeeRequest(
                "EMP-1",
                "Alex",
                "Employee",
                "employee@example.com",
                "555-0100",
                "Engineer",
                7L,
                LocalDate.of(2024, 1, 15),
                new BigDecimal("5100.00"),
                new BigDecimal("500.00"),
                new BigDecimal("250.00"),
                "Office");
    }

    private EmployeeRecord existingEmployee() {
        EmployeeRecord employee = new EmployeeRecord();
        ReflectionTestUtils.setField(employee, "id", 42L);
        employee.setEmployeeCode("EMP-1");
        employee.setFirstName("Alex");
        employee.setLastName("Employee");
        employee.setEmail("employee@example.com");
        employee.setDepartment(department);
        employee.setStatus(EmployeeRecord.EmployeeStatus.ACTIVE);
        employee.setBasicSalary(new BigDecimal("5000.00"));
        return employee;
    }
}
