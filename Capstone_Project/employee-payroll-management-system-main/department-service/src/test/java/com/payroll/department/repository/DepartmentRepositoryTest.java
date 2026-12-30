package com.payroll.department.repository;

import com.payroll.department.entity.DepartmentRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:department-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
class DepartmentRepositoryTest {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void departmentAndEmployeeMappingsUseTheExistingSharedTables() {
        DepartmentRecord department = new DepartmentRecord();
        department.setName("Engineering");
        department.setDescription("Product engineering");
        department = departmentRepository.saveAndFlush(department);

        jdbcTemplate.update("""
                INSERT INTO employees
                    (id, employee_code, first_name, last_name, email, status, department_id)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, 91L, "EMP-91", "Ari", "Worker", "ari@example.test", "ACTIVE", department.getId());

        assertEquals(1L, employeeRepository.countByDepartment_Id(department.getId()));
        assertEquals("Engineering", employeeRepository
                .findByDepartment_Id(department.getId(), org.springframework.data.domain.PageRequest.of(0, 5))
                .getContent().get(0).getDepartment().getName());
    }
}
