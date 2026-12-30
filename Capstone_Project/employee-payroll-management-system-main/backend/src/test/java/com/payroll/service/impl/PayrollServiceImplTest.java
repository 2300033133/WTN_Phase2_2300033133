package com.payroll.service.impl;

import com.payroll.dto.request.PayrollGenerateRequest;
import com.payroll.dto.response.PageResponse;
import com.payroll.dto.response.PayrollResponse;
import com.payroll.entity.Attendance;
import com.payroll.entity.Department;
import com.payroll.entity.Employee;
import com.payroll.entity.Payroll;
import com.payroll.entity.SalaryStructure;
import com.payroll.entity.LeaveRequest;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.DuplicateResourceException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.messaging.PayrollGeneratedEvent;
import com.payroll.mapper.PayrollMapper;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.PayrollRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.security.EmployeeAccessService;
import com.payroll.service.NotificationService;
import com.payroll.service.SalaryStructureService;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayrollServiceImplTest {

    @Mock
    private PayrollRepository payrollRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private AttendanceRepository attendanceRepository;
    @Mock
    private LeaveRequestRepository leaveRequestRepository;
    @Mock
    private PayrollMapper payrollMapper;
    @Mock
    private SalaryStructureService salaryStructureService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private EmployeeAccessService employeeAccessService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @InjectMocks
    private PayrollServiceImpl payrollService;

    @Test
    void approvedLeaveWithoutOnLeaveAttendanceDisablesFirstRunFullAttendanceFallback() {
        Employee employee = Employee.builder()
                .id(4L)
                .employeeCode("EMP-4")
                .firstName("Test")
                .lastName("Employee")
                .email("employee@example.com")
                .build();
        SalaryStructure salary = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(BigDecimal.valueOf(30000))
                .hra(BigDecimal.ZERO)
                .allowances(BigDecimal.ZERO)
                .effectiveFrom(LocalDate.of(2026, 1, 1))
                .build();
        when(employeeRepository.findById(4L)).thenReturn(Optional.of(employee));
        when(payrollRepository.existsByEmployeeIdAndPayMonthAndPayYear(4L, 6, 2026)).thenReturn(false);
        when(attendanceRepository.countByEmployeeIdAndAttendanceDateBetweenAndStatus(
                eq(4L), any(LocalDate.class), any(LocalDate.class), any(Attendance.AttendanceStatus.class)))
                .thenReturn(0L);
        when(attendanceRepository.findByEmployeeIdAndAttendanceDateBetween(
                4L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)))
                .thenReturn(List.of());
        when(leaveRequestRepository.findApprovedLeavesOverlappingMonth(
                4L,
                LeaveRequest.LeaveStatus.APPROVED,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30)))
                .thenReturn(List.of(LeaveRequest.builder()
                        .employee(employee)
                        .startDate(LocalDate.of(2026, 6, 10))
                        .endDate(LocalDate.of(2026, 6, 11))
                        .status(LeaveRequest.LeaveStatus.APPROVED)
                        .build()));
        when(salaryStructureService.getForPayroll(eq(employee), any(LocalDate.class))).thenReturn(salary);
        when(payrollRepository.save(any(Payroll.class))).thenAnswer(invocation -> {
            Payroll saved = invocation.getArgument(0);
            saved.setId(55L);
            return saved;
        });
        when(payrollMapper.toResponse(any(Payroll.class))).thenReturn(PayrollResponse.builder().build());

        payrollService.generatePayroll(PayrollGenerateRequest.builder()
                .employeeId(4L)
                .month(6)
                .year(2026)
                .build());

        ArgumentCaptor<Payroll> payrollCaptor = ArgumentCaptor.forClass(Payroll.class);
        verify(payrollRepository).save(payrollCaptor.capture());
        assertEquals(0, payrollCaptor.getValue().getPaidDays());
        assertEquals(BigDecimal.ZERO.setScale(2), payrollCaptor.getValue().getGrossSalary());

        ArgumentCaptor<PayrollGeneratedEvent> eventCaptor =
                ArgumentCaptor.forClass(PayrollGeneratedEvent.class);
        InOrder order = inOrder(payrollRepository, eventPublisher);
        order.verify(payrollRepository).save(any(Payroll.class));
        order.verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(new PayrollGeneratedEvent(
                55L, 4L, "employee@example.com", 6, 2026,
                payrollCaptor.getValue().getNetSalary()), eventCaptor.getValue());
    }

    @Test
    void calculatesGrossSalaryFromBasicHraAndAllowances() {
        Payroll payroll = generatePayrollForTest(
                101L, new BigDecimal("30000.00"), new BigDecimal("5000.00"),
                new BigDecimal("1000.00"), 6, 2026, 30, 0, 0);

        assertEquals(new BigDecimal("30000.00"), payroll.getBasicSalary());
        assertEquals(new BigDecimal("5000.00"), payroll.getHra());
        assertEquals(new BigDecimal("1000.00"), payroll.getAllowances());
        assertEquals(new BigDecimal("36000.00"), payroll.getGrossSalary());
    }

    @Test
    void progressiveTaxHandlesAllSlabsAndBoundaryValues() {
        assertTax(201L, "25000.00", "0.00");
        assertTax(202L, "30000.00", "250.00");
        assertTax(203L, "58333.33", "1666.67");
        assertTax(204L, "58333.34", "1666.67");
        assertTax(205L, "60000.00", "1833.33");
    }

    @Test
    void calculatesPaidDaysFromPresentHalfDayAndOnLeaveAttendance() {
        Payroll payroll = generatePayrollForTest(
                301L, new BigDecimal("30000.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                6, 2026, 10, 4, 3);

        assertEquals(30, payroll.getWorkingDays());
        assertEquals(15, payroll.getPaidDays());
    }

    @Test
    void proratesSalaryComponentsByPaidDays() {
        Payroll payroll = generatePayrollForTest(
                401L, new BigDecimal("30000.00"), new BigDecimal("6000.00"),
                new BigDecimal("3000.00"), 4, 2026, 15, 0, 0);

        assertEquals(15, payroll.getPaidDays());
        assertEquals(new BigDecimal("15000.00"), payroll.getBasicSalary());
        assertEquals(new BigDecimal("3000.00"), payroll.getHra());
        assertEquals(new BigDecimal("1500.00"), payroll.getAllowances());
        assertEquals(new BigDecimal("19500.00"), payroll.getGrossSalary());
    }

    @Test
    void leaveOnlyAttendanceDoesNotUseFullMonthFallback() {
        Payroll payroll = generatePayrollForTest(
                402L, new BigDecimal("65000.00"), new BigDecimal("15000.00"),
                new BigDecimal("6000.00"), 12, 2026, 0, 0, 3);

        assertEquals(31, payroll.getWorkingDays());
        assertEquals(3, payroll.getPaidDays());
        assertEquals(new BigDecimal("8322.56"), payroll.getGrossSalary());
    }

    @Test
    void rejectsIncompleteMonthWithoutExplicitPartialMonthOption() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .employeeId(403L)
                .month(12)
                .year(2099)
                .allowPartialMonth(false)
                .build();

        assertThrows(BadRequestException.class,
                () -> payrollService.generatePayroll(request));

        verifyNoInteractions(employeeRepository, payrollRepository, attendanceRepository,
                leaveRequestRepository, salaryStructureService, payrollMapper,
                notificationService, eventPublisher);
    }

    @Test
    void allowsIncompleteMonthWithExplicitPartialMonthOption() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .employeeId(404L)
                .month(12)
                .year(2099)
                .allowPartialMonth(true)
                .build();
        when(employeeRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.generatePayroll(request));

        verify(employeeRepository).findById(404L);
    }

    @Test
    void preventsDuplicatePayrollGeneration() {
        Employee employee = employee(501L);
        when(employeeRepository.findById(501L)).thenReturn(Optional.of(employee));
        when(payrollRepository.existsByEmployeeIdAndPayMonthAndPayYear(501L, 6, 2026))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> payrollService.generatePayroll(
                PayrollGenerateRequest.builder().employeeId(501L).month(6).year(2026).build()));

        verify(payrollRepository).existsByEmployeeIdAndPayMonthAndPayYear(501L, 6, 2026);
        verify(payrollRepository, never()).save(any(Payroll.class));
        verifyNoInteractions(attendanceRepository, payrollMapper, salaryStructureService,
                notificationService, eventPublisher);
    }

    @Test
    void rejectsPayrollGenerationForUnknownEmployee() {
        when(employeeRepository.findById(601L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> payrollService.generatePayroll(
                PayrollGenerateRequest.builder().employeeId(601L).month(6).year(2026).build()));

        verify(employeeRepository).findById(601L);
        verifyNoInteractions(payrollRepository, attendanceRepository, payrollMapper,
                salaryStructureService, notificationService, eventPublisher);
    }

    @Test
    void rejectsBulkPayrollWhenThereAreNoActiveEmployees() {
        Employee inactiveEmployee = employee(701L);
        inactiveEmployee.setStatus(Employee.EmployeeStatus.INACTIVE);
        when(employeeRepository.findAll()).thenReturn(List.of(inactiveEmployee));

        assertThrows(BadRequestException.class, () -> payrollService.generatePayroll(
                PayrollGenerateRequest.builder().month(6).year(2026).build()));

        verify(employeeRepository).findAll();
        verifyNoInteractions(payrollRepository, attendanceRepository, payrollMapper,
                salaryStructureService, notificationService, eventPublisher);
    }

    @Test
    void generatesAValidPayslipPdf() throws Exception {
        Employee employee = employee(801L);
        employee.setDepartment(Department.builder().name("Finance").build());
        Payroll payroll = payslipPayroll(employee, 901L);
        when(payrollRepository.findById(901L)).thenReturn(Optional.of(payroll));

        byte[] pdfBytes = payrollService.generatePayslipPdf(901L);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 0);
        assertTrue(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
        PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)));
        try {
            assertTrue(pdf.getNumberOfPages() > 0);
            String pdfText = PdfTextExtractor.getTextFromPage(pdf.getPage(1)).replaceAll("\\s+", " ");
            for (String expectedText : List.of(
                    "Payslip", "Test Employee", "EMP-801", "Analyst", "Department: Finance",
                    "Basic Salary", "HRA", "Allowances", "Gross Salary", "Tax Deduction",
                    "Other Deductions", "Net Salary",
                    "30000.00", "5000.00", "1000.00", "36000.00", "550.00", "0.00", "35450.00")) {
                assertTrue(pdfText.contains(expectedText), "PDF text should contain: " + expectedText);
            }
        } finally {
            pdf.close();
        }
        verify(employeeAccessService).assertCanAccess(801L);
    }

    @Test
    void deniesPayslipWhenEmployeeAccessIsRejected() {
        Employee employee = employee(802L);
        when(payrollRepository.findById(902L)).thenReturn(Optional.of(payslipPayroll(employee, 902L)));
        doThrow(new AccessDeniedException("Access denied"))
                .when(employeeAccessService).assertCanAccess(802L);

        assertThrows(AccessDeniedException.class, () -> payrollService.generatePayslipPdf(902L));

        verify(employeeAccessService).assertCanAccess(802L);
    }

    @Test
    void rejectsPayslipForUnknownPayroll() {
        when(payrollRepository.findById(903L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> payrollService.generatePayslipPdf(903L));

        verifyNoInteractions(employeeAccessService);
    }

    @Test
    void returnsPayrollHistoryForExistingEmployee() {
        Long employeeId = 1001L;
        Pageable pageable = PageRequest.of(0, 2);
        Payroll firstPayroll = Payroll.builder().id(1L).build();
        Payroll secondPayroll = Payroll.builder().id(2L).build();
        PayrollResponse firstResponse = PayrollResponse.builder().id(1L).employeeId(employeeId).build();
        PayrollResponse secondResponse = PayrollResponse.builder().id(2L).employeeId(employeeId).build();
        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(payrollRepository.findByEmployeeId(employeeId, pageable))
                .thenReturn(new PageImpl<>(List.of(firstPayroll, secondPayroll), pageable, 2));
        when(payrollMapper.toResponse(firstPayroll)).thenReturn(firstResponse);
        when(payrollMapper.toResponse(secondPayroll)).thenReturn(secondResponse);

        PageResponse<PayrollResponse> history = payrollService.getPayrollHistory(employeeId, pageable);

        assertEquals(List.of(firstResponse, secondResponse), history.getContent());
        assertEquals(0, history.getPageNumber());
        assertEquals(2, history.getPageSize());
        assertEquals(2, history.getTotalElements());
        assertEquals(1, history.getTotalPages());
        assertTrue(history.isLast());
        verify(payrollRepository).findByEmployeeId(employeeId, pageable);
    }

    @Test
    void rejectsPayrollHistoryForUnknownEmployee() {
        when(employeeRepository.existsById(1101L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getPayrollHistory(1101L, PageRequest.of(0, 10)));

        verifyNoInteractions(payrollRepository, payrollMapper);
    }

    private void assertTax(long employeeId, String monthlyGross, String expectedTax) {
        Payroll payroll = generatePayrollForTest(
                employeeId, new BigDecimal(monthlyGross), BigDecimal.ZERO, BigDecimal.ZERO,
                6, 2026, 30, 0, 0);

        assertEquals(new BigDecimal(expectedTax), payroll.getTaxDeduction());
    }

    private Payroll generatePayrollForTest(
            Long employeeId,
            BigDecimal basicSalary,
            BigDecimal hra,
            BigDecimal allowances,
            int month,
            int year,
            long presentDays,
            long halfDays,
            long onLeaveDays) {
        Employee employee = employee(employeeId);
        SalaryStructure salary = SalaryStructure.builder()
                .employee(employee)
                .basicSalary(basicSalary)
                .hra(hra)
                .allowances(allowances)
                .effectiveFrom(LocalDate.of(year, month, 1))
                .build();
        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(payrollRepository.existsByEmployeeIdAndPayMonthAndPayYear(employeeId, month, year))
                .thenReturn(false);
        when(attendanceRepository.countByEmployeeIdAndAttendanceDateBetweenAndStatus(
                employeeId, start, end, Attendance.AttendanceStatus.PRESENT)).thenReturn(presentDays);
        when(attendanceRepository.countByEmployeeIdAndAttendanceDateBetweenAndStatus(
                employeeId, start, end, Attendance.AttendanceStatus.HALF_DAY)).thenReturn(halfDays);
        when(attendanceRepository.countByEmployeeIdAndAttendanceDateBetweenAndStatus(
                employeeId, start, end, Attendance.AttendanceStatus.ON_LEAVE)).thenReturn(onLeaveDays);
        if (presentDays > 0 || halfDays > 0 || onLeaveDays > 0) {
            when(attendanceRepository.findByEmployeeIdAndAttendanceDateBetween(employeeId, start, end))
                    .thenReturn(List.of(Attendance.builder().employee(employee).build()));
        } else {
            when(attendanceRepository.findByEmployeeIdAndAttendanceDateBetween(employeeId, start, end))
                    .thenReturn(List.of());
        }
        if (onLeaveDays > 0) {
            when(leaveRequestRepository.findApprovedLeavesOverlappingMonth(
                    employeeId, LeaveRequest.LeaveStatus.APPROVED, start, end))
                    .thenReturn(List.of(LeaveRequest.builder()
                            .employee(employee)
                            .startDate(start)
                            .endDate(end)
                            .status(LeaveRequest.LeaveStatus.APPROVED)
                            .build()));
        } else {
            when(leaveRequestRepository.findApprovedLeavesOverlappingMonth(
                    employeeId, LeaveRequest.LeaveStatus.APPROVED, start, end))
                    .thenReturn(List.of());
        }
        when(salaryStructureService.getForPayroll(employee, end)).thenReturn(salary);
        when(payrollMapper.toResponse(any(Payroll.class))).thenReturn(PayrollResponse.builder().build());
        AtomicReference<Payroll> savedPayroll = new AtomicReference<>();
        when(payrollRepository.save(any(Payroll.class))).thenAnswer(invocation -> {
            Payroll saved = invocation.getArgument(0);
            saved.setId(employeeId + 2000L);
            savedPayroll.set(saved);
            return saved;
        });

        payrollService.generatePayroll(PayrollGenerateRequest.builder()
                .employeeId(employeeId)
                .month(month)
                .year(year)
                .allowPartialMonth(true)
                .build());

        assertNotNull(savedPayroll.get());
        return savedPayroll.get();
    }

    private Employee employee(Long id) {
        return Employee.builder()
                .id(id)
                .employeeCode("EMP-" + id)
                .firstName("Test")
                .lastName("Employee")
                .email("employee" + id + "@example.com")
                .designation("Analyst")
                .build();
    }

    private Payroll payslipPayroll(Employee employee, Long payrollId) {
        return Payroll.builder()
                .id(payrollId)
                .employee(employee)
                .payMonth(6)
                .payYear(2026)
                .basicSalary(new BigDecimal("30000.00"))
                .hra(new BigDecimal("5000.00"))
                .allowances(new BigDecimal("1000.00"))
                .grossSalary(new BigDecimal("36000.00"))
                .taxDeduction(new BigDecimal("550.00"))
                .otherDeductions(BigDecimal.ZERO)
                .netSalary(new BigDecimal("35450.00"))
                .workingDays(30)
                .paidDays(30)
                .build();
    }
}
