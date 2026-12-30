package com.payroll.messaging;

import com.payroll.entity.Employee;
import com.payroll.repository.EmployeeRepository;
import com.payroll.service.SalaryStructureService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeChangeEventProcessorTest {

    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final SalaryStructureService salaryStructureService = mock(SalaryStructureService.class);
    private final EmployeeChangeEventProcessor processor =
            new EmployeeChangeEventProcessor(employeeRepository, salaryStructureService);

    @Test
    void initializesSalaryStructureForCreatedEmployee() {
        Employee employee = mock(Employee.class);
        when(employeeRepository.findById(42L)).thenReturn(Optional.of(employee));

        processor.process(new EmployeeChangedEvent(1, "evt-42", "EMPLOYEE_CREATED", 42L));

        verify(salaryStructureService).createInitial(employee);
    }

    @Test
    void updatesSalaryStructureForUpdatedEmployee() {
        Employee employee = mock(Employee.class);
        when(employeeRepository.findById(42L)).thenReturn(Optional.of(employee));

        processor.process(new EmployeeChangedEvent(1, "evt-43", "EMPLOYEE_UPDATED", 42L));

        verify(salaryStructureService).updateFromEmployee(employee);
    }

    @Test
    void failsForUnknownEmployeeSoKafkaCanRetry() {
        when(employeeRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> processor.process(new EmployeeChangedEvent(1, "evt-44", "EMPLOYEE_CREATED", 42L)));
    }
}
