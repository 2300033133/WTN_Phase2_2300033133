package com.payroll.service.impl;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.payroll.controller.LeaveController;
import com.payroll.controller.PayrollController;
import com.payroll.dto.request.LeaveRequestDto;
import com.payroll.dto.request.PayrollGenerateRequest;
import com.payroll.dto.response.PageResponse;
import com.payroll.dto.response.PayrollResponse;
import com.payroll.entity.Attendance;
import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.Employee;
import com.payroll.entity.LeaveRequest;
import com.payroll.entity.Payroll;
import com.payroll.entity.RoleName;
import com.payroll.entity.SalaryStructure;
import com.payroll.entity.User;
import com.payroll.mapper.LeaveMapper;
import com.payroll.mapper.PayrollMapper;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.repository.PayrollRepository;
import com.payroll.repository.SalaryStructureRepository;
import com.payroll.security.AttendanceOwnershipService;
import com.payroll.security.CustomUserDetails;
import com.payroll.security.EmployeeAccessService;
import com.payroll.service.LeaveAttendanceOutboxService;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import com.payroll.service.NotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leave-payroll-workflow;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        EmployeeAccessService.class,
        LeaveController.class,
        PayrollController.class,
        LeaveServiceImpl.class,
        PayrollServiceImpl.class,
        SalaryStructureServiceImpl.class,
        LeaveMapper.class,
        PayrollMapper.class,
        LeavePayrollWorkflowIntegrationTest.MethodSecurityTestConfiguration.class
})
class LeavePayrollWorkflowIntegrationTest {

    @Autowired
    private LeaveController leaveController;
    @Autowired
    private PayrollController payrollController;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private AttendanceOwnershipEpochRepository ownershipRepository;
    @Autowired
    private LeaveRequestRepository leaveRequestRepository;
    @Autowired
    private PayrollRepository payrollRepository;
    @Autowired
    private SalaryStructureRepository salaryStructureRepository;

    @MockBean
    private AttendanceOwnershipService attendanceOwnershipService;
    @MockBean
    private LeaveAttendanceOutboxService leaveAttendanceOutboxService;
    @MockBean
    private LeaveAttendanceReplayCoordinationService replayCoordinationService;
    @MockBean
    private NotificationService notificationService;

    private Employee employee;
    private Employee anotherEmployee;

    @BeforeEach
    void createIsolatedWorkflowData() {
        String suffix = UUID.randomUUID().toString().substring(0, 12);
        employee = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode("WF-" + suffix)
                .firstName("Workflow")
                .lastName("Employee")
                .email("workflow-" + suffix + "@example.test")
                .status(Employee.EmployeeStatus.ACTIVE)
                .build());
        anotherEmployee = employeeRepository.saveAndFlush(Employee.builder()
                .employeeCode("WX-" + suffix)
                .firstName("Other")
                .lastName("Employee")
                .email("other-" + suffix + "@example.test")
                .status(Employee.EmployeeStatus.ACTIVE)
                .build());

        salaryStructureRepository.saveAndFlush(SalaryStructure.builder()
                .employee(employee)
                .basicSalary(new BigDecimal("31000.00"))
                .hra(BigDecimal.ZERO)
                .allowances(BigDecimal.ZERO)
                .effectiveFrom(LocalDate.of(2020, 1, 1))
                .build());

        AttendanceOwnershipEpoch ownership = new AttendanceOwnershipEpoch();
        ownership.setSingletonId(1);
        ownership.setOwnerMode(AttendanceOwnerMode.LEGACY);
        ownership.setActiveEpoch(1L);
        ownershipRepository.saveAndFlush(ownership);
        when(attendanceOwnershipService.lockCurrentForLeaveApproval())
                .thenAnswer(invocation -> ownershipRepository.findById(1).orElseThrow());
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeLeaveApprovalFlowsThroughLegacyAttendancePayrollAndPayslipAuthorization() throws Exception {
        YearMonth payrollMonth = YearMonth.now();
        LocalDate leaveDate = payrollMonth.atEndOfMonth();

        authenticate(RoleName.EMPLOYEE, employee, "workflow-employee");
        var submitted = leaveController.applyLeave(
                new LeaveRequestDto(leaveDate, leaveDate, "Integration workflow"));
        assertEquals(HttpStatus.CREATED, submitted.getStatusCode());

        LeaveRequest leave = leaveRequestRepository.findAll().stream()
                .filter(request -> request.getEmployee().getId().equals(employee.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(LeaveRequest.LeaveStatus.PENDING, leave.getStatus());

        assertThrows(AccessDeniedException.class,
                () -> leaveController.approveLeave(leave.getId(), null));
        assertEquals(LeaveRequest.LeaveStatus.PENDING,
                leaveRequestRepository.findById(leave.getId()).orElseThrow().getStatus());

        authenticate(RoleName.HR, null, "workflow-hr");
        var approved = leaveController.approveLeave(leave.getId(), null);
        assertEquals("APPROVED", approved.getBody().getData().getStatus());
        assertEquals("workflow-hr", approved.getBody().getData().getApprovedBy());

        Attendance leaveAttendance = attendanceRepository
                .findByEmployeeIdAndAttendanceDate(employee.getId(), leaveDate)
                .orElseThrow();
        assertEquals(Attendance.AttendanceStatus.ON_LEAVE, leaveAttendance.getStatus());

        var generated = payrollController.generatePayroll(PayrollGenerateRequest.builder()
                .employeeId(employee.getId())
                .month(payrollMonth.getMonthValue())
                .year(payrollMonth.getYear())
                .allowPartialMonth(true)
                .build());
        assertEquals(HttpStatus.OK, generated.getStatusCode());

        Payroll payroll = payrollRepository.findAll().stream()
                .filter(record -> record.getEmployee().getId().equals(employee.getId()))
                .findFirst()
                .orElseThrow();
        BigDecimal dailyRatio = BigDecimal.ONE.divide(
                BigDecimal.valueOf(payrollMonth.lengthOfMonth()), 6, RoundingMode.HALF_UP);
        BigDecimal expectedGross = new BigDecimal("31000.00")
                .multiply(dailyRatio).setScale(2, RoundingMode.HALF_UP);
        assertEquals(1, payroll.getPaidDays());
        assertEquals(payrollMonth.lengthOfMonth(), payroll.getWorkingDays());
        assertEquals(expectedGross, payroll.getGrossSalary());

        authenticate(RoleName.EMPLOYEE, employee, "workflow-employee");
        var history = payrollController.getMyPayrollHistory(0, 10);
        PageResponse<PayrollResponse> historyPage = history.getBody().getData();
        assertEquals(1, historyPage.getTotalElements());
        assertEquals(payroll.getId(), historyPage.getContent().get(0).getId());
        assertEquals(employee.getId(), historyPage.getContent().get(0).getEmployeeId());

        var payslip = payrollController.downloadPayslip(payroll.getId());
        assertEquals(MediaType.APPLICATION_PDF, payslip.getHeaders().getContentType());
        String payslipText;
        try (PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(payslip.getBody())))) {
            payslipText = PdfTextExtractor.getTextFromPage(pdf.getPage(1));
        }
        assertTrue(payslipText.contains("Workflow Employee"));
        assertTrue(payslipText.contains(employee.getEmployeeCode()));

        authenticate(RoleName.EMPLOYEE, anotherEmployee, "other-employee");
        assertThrows(AccessDeniedException.class,
                () -> payrollController.getPayrollHistory(employee.getId(), 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> payrollController.downloadPayslip(payroll.getId()));
    }

    private void authenticate(RoleName role, Employee linkedEmployee, String username) {
        User user = User.builder()
                .username(username)
                .email(username + "@example.test")
                .password("test-only")
                .role(role)
                .employee(linkedEmployee)
                .enabled(true)
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityTestConfiguration {
    }
}
