package com.payroll.service.impl;

import com.payroll.dto.request.SalaryStructureRequest;
import com.payroll.dto.response.SalaryStructureResponse;
import com.payroll.entity.Employee;
import com.payroll.entity.SalaryStructure;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.SalaryStructureRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalaryStructureServiceImplTest {

    private static final Long EMPLOYEE_ID = 17L;

    @Mock
    private SalaryStructureRepository salaryStructureRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @InjectMocks
    private SalaryStructureServiceImpl salaryStructureService;

    @Test
    void createsSalaryStructureForExistingEmployee() {
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200.00"), money("1200.00"), money("350.00"));
        LocalDate effectiveFrom = LocalDate.of(2025, 1, 1);
        SalaryStructureRequest request = request(
                EMPLOYEE_ID, effectiveFrom, money("6000.00"), money("1500.00"), money("400.00"));
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, effectiveFrom))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.save(any(SalaryStructure.class))).thenAnswer(invocation -> {
            SalaryStructure saved = invocation.getArgument(0);
            saved.setId(91L);
            return saved;
        });

        SalaryStructureResponse response = salaryStructureService.create(request);

        ArgumentCaptor<SalaryStructure> captor = ArgumentCaptor.forClass(SalaryStructure.class);
        verify(salaryStructureRepository).save(captor.capture());
        SalaryStructure saved = captor.getValue();
        assertSame(employee, saved.getEmployee());
        assertAmounts(saved, "6000.00", "1500.00", "400.00");
        assertEquals(effectiveFrom, saved.getEffectiveFrom());
        assertEquals(91L, response.getId());
        assertEquals(EMPLOYEE_ID, response.getEmployeeId());
        assertEquals(effectiveFrom, response.getEffectiveFrom());
        assertAmounts(response, "6000.00", "1500.00", "400.00");
        verify(employeeRepository).findById(EMPLOYEE_ID);
        verify(salaryStructureRepository).findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, effectiveFrom);
    }

    @Test
    void createThrowsWhenEmployeeDoesNotExist() {
        SalaryStructureRequest request = request(
                EMPLOYEE_ID, LocalDate.of(2025, 1, 1), money("6000"), money("1500"), money("400"));
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> salaryStructureService.create(request));

        verifyNoInteractions(salaryStructureRepository);
    }

    @Test
    void updatesExistingStructureForSameEmployeeAndEffectiveDate() {
        LocalDate effectiveFrom = LocalDate.of(2025, 2, 1);
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200"), money("1200"), money("350"));
        SalaryStructure existing = salary(employee, 34L, effectiveFrom,
                money("5500"), money("1300"), money("300"));
        SalaryStructureRequest request = request(
                EMPLOYEE_ID, effectiveFrom, money("6100"), money("1600"), money("450"));
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
        when(salaryStructureRepository.findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, effectiveFrom))
                .thenReturn(Optional.of(existing));
        when(salaryStructureRepository.save(existing)).thenReturn(existing);

        SalaryStructureResponse response = salaryStructureService.create(request);

        verify(salaryStructureRepository).save(existing);
        assertSame(employee, existing.getEmployee());
        assertEquals(34L, existing.getId());
        assertEquals(effectiveFrom, existing.getEffectiveFrom());
        assertAmounts(existing, "6100", "1600", "450");
        assertEquals(EMPLOYEE_ID, response.getEmployeeId());
        assertEquals(effectiveFrom, response.getEffectiveFrom());
        assertAmounts(response, "6100", "1600", "450");
    }

    @Test
    void returnsSalaryHistoryInDescendingEffectiveDateOrder() {
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200"), money("1200"), money("350"));
        SalaryStructure newest = salary(employee, 3L, LocalDate.of(2025, 1, 1),
                money("6000"), money("1500"), money("400"));
        SalaryStructure middle = salary(employee, 2L, LocalDate.of(2024, 1, 1),
                money("5500"), money("1300"), money("350"));
        SalaryStructure oldest = salary(employee, 1L, LocalDate.of(2023, 1, 1),
                money("5000"), money("1100"), money("300"));
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
        when(salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenReturn(Optional.of(newest));
        when(salaryStructureRepository.findByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenReturn(List.of(newest, middle, oldest));

        List<SalaryStructureResponse> history = salaryStructureService.getHistory(EMPLOYEE_ID);

        assertEquals(List.of(
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2023, 1, 1)),
                history.stream().map(SalaryStructureResponse::getEffectiveFrom).toList());
        assertEquals(List.of(3L, 2L, 1L), history.stream().map(SalaryStructureResponse::getId).toList());
        assertAmounts(history.get(0), "6000", "1500", "400");
        verify(salaryStructureRepository).findByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID);
        verify(salaryStructureRepository, never()).save(any(SalaryStructure.class));
    }

    @Test
    void createsInitialSalaryStructureWhenHistoryIsEmpty() {
        LocalDate dateOfJoining = LocalDate.of(2021, 6, 14);
        Employee employee = employee(EMPLOYEE_ID, dateOfJoining,
                money("4800.00"), money("900.00"), money("275.00"));
        AtomicReference<SalaryStructure> stored = new AtomicReference<>();
        when(employeeRepository.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
        when(salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.save(any(SalaryStructure.class))).thenAnswer(invocation -> {
            SalaryStructure saved = invocation.getArgument(0);
            saved.setId(41L);
            stored.set(saved);
            return saved;
        });
        when(salaryStructureRepository.findByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenAnswer(invocation -> List.of(stored.get()));

        List<SalaryStructureResponse> history = salaryStructureService.getHistory(EMPLOYEE_ID);

        ArgumentCaptor<SalaryStructure> captor = ArgumentCaptor.forClass(SalaryStructure.class);
        verify(salaryStructureRepository).save(captor.capture());
        SalaryStructure initial = captor.getValue();
        assertSame(employee, initial.getEmployee());
        assertEquals(dateOfJoining, initial.getEffectiveFrom());
        assertAmounts(initial, "4800.00", "900.00", "275.00");
        assertEquals(1, history.size());
        assertEquals(EMPLOYEE_ID, history.get(0).getEmployeeId());
        assertEquals(dateOfJoining, history.get(0).getEffectiveFrom());
        assertAmounts(history.get(0), "4800.00", "900.00", "275.00");
        verify(salaryStructureRepository, times(2))
                .findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID);
    }

    @Test
    void selectsSalaryStructureApplicableToHistoricalPayrollDate() {
        LocalDate payrollDate = LocalDate.of(2024, 9, 30);
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200"), money("1200"), money("350"));
        SalaryStructure historical = salary(employee, 26L, LocalDate.of(2024, 1, 1),
                money("5600"), money("1350"), money("375"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, payrollDate))
                .thenReturn(Optional.of(historical));

        SalaryStructure selected = salaryStructureService.getForPayroll(employee, payrollDate);

        assertSame(historical, selected);
        assertEquals(EMPLOYEE_ID, selected.getEmployee().getId());
        assertEquals(LocalDate.of(2024, 1, 1), selected.getEffectiveFrom());
        assertAmounts(selected, "5600", "1350", "375");
        verify(salaryStructureRepository)
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, payrollDate);
        verify(salaryStructureRepository, never()).save(any(SalaryStructure.class));
    }

    @Test
    void doesNotSelectSalaryStructureEffectiveAfterPayrollDate() {
        LocalDate payrollDate = LocalDate.of(2024, 12, 31);
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200"), money("1200"), money("350"));
        SalaryStructure future = salary(employee, 39L, LocalDate.of(2025, 1, 1),
                money("9000"), money("2500"), money("800"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, payrollDate))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenReturn(Optional.of(future));

        SalaryStructure selected = salaryStructureService.getForPayroll(employee, payrollDate);

        assertNotSame(future, selected);
        assertEquals(EMPLOYEE_ID, selected.getEmployee().getId());
        assertEquals(LocalDate.of(2020, 4, 15), selected.getEffectiveFrom());
        assertTrue(selected.getEffectiveFrom().isBefore(payrollDate));
        assertAmounts(selected, "5200", "1200", "350");
        verify(salaryStructureRepository, times(2))
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, payrollDate);
        verify(salaryStructureRepository).findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID);
        verify(salaryStructureRepository, never()).save(any(SalaryStructure.class));
    }

    @Test
    void doesNotCreateSalaryRecordWhenValuesAreUnchanged() {
        LocalDate today = LocalDate.now();
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("5200.0"), money("1200.00"), money("350"));
        SalaryStructure latest = salary(employee, 50L, today.minusMonths(1),
                money("5200.00"), money("1200.0"), money("350.00"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, today))
                .thenReturn(Optional.of(latest));

        salaryStructureService.updateFromEmployee(employee);

        verify(salaryStructureRepository)
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, today);
        verify(salaryStructureRepository, never()).findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, today);
        verify(salaryStructureRepository, never()).save(any(SalaryStructure.class));
    }

    @Test
    void createsCurrentDateSalaryRecordWhenValuesChangeAndNoRecordExistsToday() {
        LocalDate today = LocalDate.now();
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("6100.00"), money("1500.00"), money("425.00"));
        SalaryStructure latest = salary(employee, 51L, today.minusMonths(1),
                money("6000.00"), money("1400.00"), money("400.00"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, today))
                .thenReturn(Optional.of(latest));
        when(salaryStructureRepository.findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, today))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.save(any(SalaryStructure.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        salaryStructureService.updateFromEmployee(employee);

        ArgumentCaptor<SalaryStructure> captor = ArgumentCaptor.forClass(SalaryStructure.class);
        verify(salaryStructureRepository).save(captor.capture());
        SalaryStructure created = captor.getValue();
        assertSame(employee, created.getEmployee());
        assertEquals(EMPLOYEE_ID, created.getEmployee().getId());
        assertEquals(today, created.getEffectiveFrom());
        assertAmounts(created, "6100.00", "1500.00", "425.00");
        verify(salaryStructureRepository).findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, today);
    }

    @Test
    void updatesExistingCurrentDateSalaryWhenValuesChange() {
        LocalDate today = LocalDate.now();
        Employee employee = employee(EMPLOYEE_ID, LocalDate.of(2020, 4, 15),
                money("6100.00"), money("1500.00"), money("425.00"));
        SalaryStructure current = salary(employee, 52L, today,
                money("6000.00"), money("1400.00"), money("400.00"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, today))
                .thenReturn(Optional.of(current));
        when(salaryStructureRepository.findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, today))
                .thenReturn(Optional.of(current));
        when(salaryStructureRepository.save(current)).thenReturn(current);

        salaryStructureService.updateFromEmployee(employee);

        verify(salaryStructureRepository).save(current);
        assertSame(employee, current.getEmployee());
        assertEquals(52L, current.getId());
        assertEquals(today, current.getEffectiveFrom());
        assertAmounts(current, "6100.00", "1500.00", "425.00");
    }

    @Test
    void createsInitialSalaryWhenNoSalaryAppliesToCurrentDate() {
        LocalDate today = LocalDate.now();
        LocalDate dateOfJoining = LocalDate.of(2022, 5, 10);
        Employee employee = employee(EMPLOYEE_ID, dateOfJoining,
                money("5000.00"), money("1000.00"), money("250.00"));
        when(salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        EMPLOYEE_ID, today))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID))
                .thenReturn(Optional.empty());
        when(salaryStructureRepository.save(any(SalaryStructure.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        salaryStructureService.updateFromEmployee(employee);

        ArgumentCaptor<SalaryStructure> captor = ArgumentCaptor.forClass(SalaryStructure.class);
        verify(salaryStructureRepository).save(captor.capture());
        SalaryStructure initial = captor.getValue();
        assertSame(employee, initial.getEmployee());
        assertEquals(EMPLOYEE_ID, initial.getEmployee().getId());
        assertEquals(dateOfJoining, initial.getEffectiveFrom());
        assertAmounts(initial, "5000.00", "1000.00", "250.00");
        verify(salaryStructureRepository).findFirstByEmployeeIdOrderByEffectiveFromDesc(EMPLOYEE_ID);
        verify(salaryStructureRepository, never()).findByEmployeeIdAndEffectiveFrom(EMPLOYEE_ID, today);
    }

    private Employee employee(
            Long employeeId,
            LocalDate dateOfJoining,
            BigDecimal basicSalary,
            BigDecimal hra,
            BigDecimal allowances) {
        return Employee.builder()
                .id(employeeId)
                .firstName("Test")
                .lastName("Employee")
                .dateOfJoining(dateOfJoining)
                .basicSalary(basicSalary)
                .hra(hra)
                .allowances(allowances)
                .build();
    }

    private SalaryStructure salary(
            Employee employee,
            Long id,
            LocalDate effectiveFrom,
            BigDecimal basicSalary,
            BigDecimal hra,
            BigDecimal allowances) {
        return SalaryStructure.builder()
                .id(id)
                .employee(employee)
                .effectiveFrom(effectiveFrom)
                .basicSalary(basicSalary)
                .hra(hra)
                .allowances(allowances)
                .build();
    }

    private SalaryStructureRequest request(
            Long employeeId,
            LocalDate effectiveFrom,
            BigDecimal basicSalary,
            BigDecimal hra,
            BigDecimal allowances) {
        SalaryStructureRequest request = new SalaryStructureRequest();
        request.setEmployeeId(employeeId);
        request.setEffectiveFrom(effectiveFrom);
        request.setBasicSalary(basicSalary);
        request.setHra(hra);
        request.setAllowances(allowances);
        return request;
    }

    private BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    private void assertAmounts(SalaryStructure structure, String basic, String hra, String allowances) {
        assertEquals(money(basic), structure.getBasicSalary());
        assertEquals(money(hra), structure.getHra());
        assertEquals(money(allowances), structure.getAllowances());
    }

    private void assertAmounts(
            SalaryStructureResponse response,
            String basic,
            String hra,
            String allowances) {
        assertEquals(money(basic), response.getBasicSalary());
        assertEquals(money(hra), response.getHra());
        assertEquals(money(allowances), response.getAllowances());
    }
}
