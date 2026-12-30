package com.payroll.config;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseSeedInitializationTest {

    private JdbcTemplate jdbcTemplate;
    private JdbcDataSource dataSource;

    @BeforeEach
    void createIsolatedSchema() {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:seed-init-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        dataSource.setPassword("");
        jdbcTemplate = new JdbcTemplate(dataSource);

        jdbcTemplate.execute("""
                CREATE TABLE departments (
                    id BIGINT PRIMARY KEY,
                    name VARCHAR(100) NOT NULL UNIQUE,
                    description VARCHAR(255),
                    created_at TIMESTAMP
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE employees (
                    id BIGINT PRIMARY KEY,
                    employee_code VARCHAR(20) NOT NULL UNIQUE,
                    first_name VARCHAR(50) NOT NULL,
                    last_name VARCHAR(50) NOT NULL,
                    email VARCHAR(100) NOT NULL UNIQUE,
                    phone VARCHAR(20),
                    designation VARCHAR(100),
                    department_id BIGINT,
                    date_of_joining DATE,
                    basic_salary DECIMAL(12,2),
                    hra DECIMAL(12,2),
                    allowances DECIMAL(12,2),
                    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                    address VARCHAR(255),
                    created_at TIMESTAMP,
                    updated_at TIMESTAMP,
                    CONSTRAINT fk_employees_department
                        FOREIGN KEY (department_id) REFERENCES departments(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE attendance (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    employee_id BIGINT NOT NULL,
                    attendance_date DATE NOT NULL,
                    check_in_time TIMESTAMP,
                    check_out_time TIMESTAMP,
                    status VARCHAR(20) NOT NULL DEFAULT 'PRESENT',
                    CONSTRAINT uq_attendance_employee_date UNIQUE (employee_id, attendance_date),
                    CONSTRAINT fk_attendance_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE leave_requests (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    employee_id BIGINT NOT NULL,
                    start_date DATE NOT NULL,
                    end_date DATE NOT NULL,
                    reason VARCHAR(500),
                    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                    created_at TIMESTAMP,
                    CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
                )
                """);
    }

    @Test
    void repeatedSeedInitializationDoesNotDuplicateOrOverwriteRecords() {
        runSeedScript();

        jdbcTemplate.update("UPDATE departments SET description = 'Preserve this department' WHERE id = 1");
        jdbcTemplate.update("UPDATE employees SET first_name = 'Preserve' WHERE id = 3");
        jdbcTemplate.update("""
                UPDATE attendance SET status = 'ABSENT'
                WHERE employee_id = 3 AND attendance_date = '2023-07-02'
                """);
        jdbcTemplate.update("""
                UPDATE leave_requests SET status = 'APPROVED'
                WHERE employee_id = 3 AND reason = 'Family function'
                """);

        int departmentCount = countRows("departments");
        int employeeCount = countRows("employees");
        int attendanceCount = countRows("attendance");
        int leaveCount = countRows("leave_requests");

        runSeedScript();

        assertEquals(departmentCount, countRows("departments"));
        assertEquals(employeeCount, countRows("employees"));
        assertEquals(attendanceCount, countRows("attendance"));
        assertEquals(leaveCount, countRows("leave_requests"));
        assertEquals("Preserve this department",
                jdbcTemplate.queryForObject("SELECT description FROM departments WHERE id = 1", String.class));
        assertEquals("Preserve",
                jdbcTemplate.queryForObject("SELECT first_name FROM employees WHERE id = 3", String.class));
        assertEquals("ABSENT", jdbcTemplate.queryForObject("""
                SELECT status FROM attendance
                WHERE employee_id = 3 AND attendance_date = '2023-07-02'
                """, String.class));
        assertEquals("APPROVED", jdbcTemplate.queryForObject("""
                SELECT status FROM leave_requests
                WHERE employee_id = 3 AND reason = 'Family function'
                """, String.class));
    }

    @Test
    void seedsSkipConflictingExistingIdsAndUniqueKeys() {
        jdbcTemplate.update("INSERT INTO departments (id, name) VALUES (1, 'Existing Engineering')");
        jdbcTemplate.update("INSERT INTO departments (id, name) VALUES (2, 'Human Resources')");
        jdbcTemplate.update("INSERT INTO departments (id, name) VALUES (3, 'Existing Finance')");
        jdbcTemplate.update("INSERT INTO departments (id, name) VALUES (99, 'Engineering')");

        insertEmployee(1, "OTHER-1", "other1@example.test", 1);
        insertEmployee(99, "EMP-1002", "other99@example.test", 2);
        insertEmployee(3, "OTHER-3", "other3@example.test", 1);
        insertEmployee(98, "OTHER-98", "john.doe@payroll.local", 1);

        runSeedScript();
        runSeedScript();

        assertEquals(4, countRows("departments"));
        assertEquals(4, countRows("employees"));
        assertEquals(0, countRows("attendance"));
        assertEquals(0, countRows("leave_requests"));
        assertEquals("Existing Engineering",
                jdbcTemplate.queryForObject("SELECT name FROM departments WHERE id = 1", String.class));
        assertEquals("EMP-1002",
                jdbcTemplate.queryForObject("SELECT employee_code FROM employees WHERE id = 99", String.class));
    }

    private void insertEmployee(long id, String employeeCode, String email, long departmentId) {
        jdbcTemplate.update("""
                INSERT INTO employees (
                    id, employee_code, first_name, last_name, email, department_id, status
                ) VALUES (?, ?, 'Existing', 'Employee', ?, ?, 'ACTIVE')
                """, id, employeeCode, email, departmentId);
    }

    private int countRows(String tableName) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName, Integer.class);
    }

    private void runSeedScript() {
        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(new ClassPathResource("data.sql"));
        DatabasePopulatorUtils.execute(populator, dataSource);
    }
}
