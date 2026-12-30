package com.payroll.attendance;

import com.payroll.attendance.exception.AuthContextUnavailableException;
import com.payroll.attendance.exception.InvalidBearerTokenException;
import com.payroll.attendance.security.BackendAuthContextClient;
import com.payroll.attendance.security.EmployeeAuthContextResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-api;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.attendance.ownership-epoch=7",
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
@AutoConfigureMockMvc
class AttendanceApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private BackendAuthContextClient authContextClient;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("delete from attendance");
        jdbcTemplate.update("delete from attendance_ownership_epoch");
        jdbcTemplate.update("delete from employees");
        jdbcTemplate.update(
                "insert into attendance_ownership_epoch (singleton_id, owner_mode, active_epoch) values (1, 'ATTENDANCE_SERVICE', 7)");
        jdbcTemplate.update(
                "insert into employees (id, first_name, last_name) values (?, ?, ?)",
                1L, "Avery", "Employee");
        jdbcTemplate.update(
                "insert into employees (id, first_name, last_name) values (?, ?, ?)",
                2L, "Jordan", "Employee");

        when(authContextClient.validate(anyString())).thenAnswer(invocation -> {
            String header = invocation.getArgument(0);
            String[] parts = header.substring("Bearer ".length()).split(":");
            String role = parts[0];
            Long employeeId = "none".equals(parts[1]) ? null : Long.valueOf(parts[1]);
            return new EmployeeAuthContextResponse(10L, "test-user", role, true, employeeId);
        });
    }

    @Test
    void checkInAndCheckOutKeepResponseContractAndRejectDuplicates() throws Exception {
        mockMvc.perform(post("/api/attendance/check-out")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No check-in record found for today"));

        mockMvc.perform(post("/api/attendance/check-in")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Checked in successfully"))
                .andExpect(jsonPath("$.data.employeeId").value(1))
                .andExpect(jsonPath("$.data.employeeName").value("Avery Employee"))
                .andExpect(jsonPath("$.data.status").value("PRESENT"))
                .andExpect(jsonPath("$.data.checkInTime").isNotEmpty());

        mockMvc.perform(post("/api/attendance/check-in")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Already checked in today"));

        mockMvc.perform(post("/api/attendance/check-out")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkOutTime").isNotEmpty());

        mockMvc.perform(post("/api/attendance/check-out")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Already checked out today"));
    }

    @Test
    void historyPreservesPaginationSortingAndEmployeeName() throws Exception {
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, check_in_time, status) values (?, ?, ?, ?)",
                1L, LocalDate.now().minusDays(2), LocalDateTime.now(), "PRESENT");
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, check_in_time, status) values (?, ?, ?, ?)",
                1L, LocalDate.now().minusDays(1), LocalDateTime.now(), "HALF_DAY");
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, check_in_time, status) values (?, ?, ?, ?)",
                1L, LocalDate.now(), LocalDateTime.now(), "PRESENT");

        mockMvc.perform(get("/api/attendance/history/1?page=-4&size=0")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageNumber").value(0))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(3))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].attendanceDate")
                        .value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.data.content[0].employeeName").value("Avery Employee"));
    }

    @Test
    void monthlySummaryCountsAllExistingStatusesAndRejectsInvalidMonth() throws Exception {
        LocalDate monthStart = LocalDate.now().withDayOfMonth(1);
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, status) values (?, ?, ?)",
                1L, monthStart, "PRESENT");
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, status) values (?, ?, ?)",
                1L, monthStart.plusDays(1), "ABSENT");
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, status) values (?, ?, ?)",
                1L, monthStart.plusDays(2), "HALF_DAY");
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, status) values (?, ?, ?)",
                1L, monthStart.plusDays(3), "ON_LEAVE");

        int month = java.time.LocalDate.now().getMonthValue();
        int year = java.time.LocalDate.now().getYear();
        mockMvc.perform(get("/api/attendance/summary/1")
                        .param("month", String.valueOf(month))
                        .param("year", String.valueOf(year))
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.employeeId").value(1))
                .andExpect(jsonPath("$.data.presentDays").value(1))
                .andExpect(jsonPath("$.data.absentDays").value(1))
                .andExpect(jsonPath("$.data.halfDays").value(1))
                .andExpect(jsonPath("$.data.onLeaveDays").value(1))
                .andExpect(jsonPath("$.data.totalWorkingDays")
                        .value(java.time.YearMonth.now().lengthOfMonth()));

        mockMvc.perform(get("/api/attendance/summary/1")
                        .param("month", "13")
                        .param("year", String.valueOf(year))
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.errors").doesNotExist());

        mockMvc.perform(get("/api/attendance/summary/1")
                        .param("month", String.valueOf(month))
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));

        mockMvc.perform(get("/api/attendance/history/not-an-id")
                        .header("Authorization", "Bearer ADMIN:1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    @Test
    void enforcesAuthenticationRolesOwnershipAndLinkedEmployeeRequirement() throws Exception {
        mockMvc.perform(get("/api/attendance/history/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Unauthorized: authentication token is missing or invalid"));

        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer EMPLOYEE:2"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/attendance/history/2")
                        .header("Authorization", "Bearer HR:1"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attendance/history/2")
                        .header("Authorization", "Bearer ADMIN:1"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/attendance/check-in")
                        .header("Authorization", "Bearer EMPLOYEE:none"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Current user is not linked to an employee profile"));

        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer OTHER:1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void failsClosedForInvalidTokensAndAuthContextOutage() throws Exception {
        doThrow(new InvalidBearerTokenException())
                .when(authContextClient).validate("Bearer invalid");
        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Unauthorized: authentication token is missing or invalid"));

        doThrow(new AuthContextUnavailableException())
                .when(authContextClient).validate("Bearer unavailable");
        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer unavailable"))
                .andExpect(status().isServiceUnavailable());

        doThrow(new com.payroll.attendance.exception.InternalServiceAuthenticationException())
                .when(authContextClient).validate("Bearer internal-denied");
        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer internal-denied"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message")
                        .value("AttendanceService internal authentication is not configured or was rejected"));
    }

    @Test
    void refusesWritesUnlessTheDurableOwnerAndEpochMatch() throws Exception {
        setOwnership("LEGACY", 1L);
        mockMvc.perform(get("/api/attendance/history/1")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance/summary/1")
                        .param("month", String.valueOf(LocalDate.now().getMonthValue()))
                        .param("year", String.valueOf(LocalDate.now().getYear()))
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isOk());

        assertWritesRejected();

        setOwnership("ATTENDANCE_SERVICE", 6L);
        assertWritesRejected();

        jdbcTemplate.update("delete from attendance_ownership_epoch");
        assertWritesRejected();
    }

    private void setOwnership(String mode, long epoch) {
        jdbcTemplate.update("delete from attendance_ownership_epoch");
        jdbcTemplate.update(
                "insert into attendance_ownership_epoch (singleton_id, owner_mode, active_epoch) values (1, ?, ?)",
                mode, epoch);
    }

    private void assertWritesRejected() throws Exception {
        mockMvc.perform(post("/api/attendance/check-in")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/attendance/check-out")
                        .header("Authorization", "Bearer EMPLOYEE:1"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false));
        org.assertj.core.api.Assertions.assertThat(
                jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
    }
}
