package com.payroll.employee.repository;

import com.payroll.employee.entity.EmployeeChangeOutbox;
import com.payroll.employee.entity.EmployeeRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class EmployeeRepositoryTest {

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeChangeOutboxRepository outboxRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void mapsExistingEmployeeAndDepartmentTablesAndStoresOutboxSeparately() {
        jdbcTemplate.update("INSERT INTO departments (id, name) VALUES (?, ?)", 7L, "Engineering");
        var department = departmentRepository.findById(7L).orElseThrow();

        EmployeeRecord employee = new EmployeeRecord();
        employee.setEmployeeCode("EMP-7");
        employee.setFirstName("Test");
        employee.setLastName("Employee");
        employee.setEmail("test.employee@example.com");
        employee.setDepartment(department);
        employee.setBasicSalary(new BigDecimal("5100.00"));
        employee.setStatus(EmployeeRecord.EmployeeStatus.ACTIVE);
        EmployeeRecord saved = employeeRepository.saveAndFlush(employee);

        EmployeeRecord loaded = employeeRepository.findById(saved.getId()).orElseThrow();
        assertEquals(7L, loaded.getDepartment().getId());
        assertEquals("Engineering", loaded.getDepartment().getName());

        EmployeeChangeOutbox outbox = new EmployeeChangeOutbox();
        outbox.setEventId("evt-test-1");
        outbox.setEmployeeId(saved.getId());
        outbox.setEventType("EMPLOYEE_CREATED");
        outbox.setPayload("{\"eventVersion\":1}");
        outboxRepository.saveAndFlush(outbox);

        assertTrue(outboxRepository.findById("evt-test-1").isPresent());
        assertEquals(1, employeeRepository.count());
    }
}
