package com.payroll.messaging;

import com.payroll.entity.Employee;
import com.payroll.repository.EmployeeRepository;
import com.payroll.service.SalaryStructureService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EmployeeChangeEventProcessor {

    private static final Logger log = LoggerFactory.getLogger(EmployeeChangeEventProcessor.class);

    private final EmployeeRepository employeeRepository;
    private final SalaryStructureService salaryStructureService;

    public EmployeeChangeEventProcessor(
            EmployeeRepository employeeRepository,
            SalaryStructureService salaryStructureService) {
        this.employeeRepository = employeeRepository;
        this.salaryStructureService = salaryStructureService;
    }

    @Transactional
    public void process(EmployeeChangedEvent event) {
        Employee employee = employeeRepository.findById(event.employeeId())
                .orElseThrow(() -> new IllegalStateException(
                        "Employee from event was not found: " + event.employeeId()));

        if (EmployeeChangedEvent.CREATED.equals(event.eventType())) {
            salaryStructureService.createInitial(employee);
        } else if (EmployeeChangedEvent.UPDATED.equals(event.eventType())) {
            salaryStructureService.updateFromEmployee(employee);
        } else {
            throw new IllegalArgumentException("Unsupported employee event type: " + event.eventType());
        }

        log.info("Processed employee change event eventId={} eventType={} employeeId={}",
                event.eventId(), event.eventType(), event.employeeId());
    }
}
