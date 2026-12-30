package com.payroll.service.impl;

import com.payroll.dto.request.LeaveDecisionRequest;
import com.payroll.dto.request.LeaveRequestDto;
import com.payroll.dto.response.LeaveBalanceResponse;
import com.payroll.entity.Attendance;
import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.Employee;
import com.payroll.entity.LeaveRequest;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.mapper.LeaveMapper;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.security.AttendanceOwnershipService;
import com.payroll.service.LeaveAttendanceOutboxService;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import com.payroll.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveServiceImplTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private LeaveMapper leaveMapper;
    @Mock
    private AttendanceRepository attendanceRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AttendanceOwnershipService attendanceOwnershipService;
    @Mock
    private LeaveAttendanceOutboxService leaveAttendanceOutboxService;
    @Mock
    private LeaveAttendanceReplayCoordinationService replayCoordinationService;
    @InjectMocks
    private LeaveServiceImpl leaveService;

    @Test
    void approvingLeaveCreatesOnLeaveAttendanceForEachDateAndNotifiesEmployee() {
        Employee employee = Employee.builder().id(12L).build();
        LeaveRequest leave = LeaveRequest.builder()
                .id(3L)
                .employee(employee)
                .startDate(LocalDate.of(2026, 12, 24))
                .endDate(LocalDate.of(2026, 12, 26))
                .status(LeaveRequest.LeaveStatus.PENDING)
                .build();
        stubLegacyOwnership();
        when(leaveRequestRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(leave));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(eq(12L), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        leaveService.approveLeave(3L, "manager", new LeaveDecisionRequest());

        ArgumentCaptor<Attendance> attendanceCaptor = ArgumentCaptor.forClass(Attendance.class);
        verify(attendanceRepository, times(3)).save(attendanceCaptor.capture());
        assertEquals(3, attendanceCaptor.getAllValues().size());
        assertEquals(LocalDate.of(2026, 12, 24),
                attendanceCaptor.getAllValues().get(0).getAttendanceDate());
        assertEquals(LocalDate.of(2026, 12, 26),
                attendanceCaptor.getAllValues().get(2).getAttendanceDate());
        attendanceCaptor.getAllValues().forEach(record ->
                assertEquals(Attendance.AttendanceStatus.ON_LEAVE, record.getStatus()));
        verify(notificationService).notifyLeaveDecision(leave);
        verify(leaveAttendanceOutboxService, never()).recordApproval(any(), anyLong());
    }

    @Test
    void approvingLeaveChangesExistingAbsenceToOnLeave() {
        Employee employee = Employee.builder().id(12L).build();
        LocalDate leaveDate = LocalDate.of(2026, 12, 24);
        Attendance absent = Attendance.builder()
                .employee(employee)
                .attendanceDate(leaveDate)
                .status(Attendance.AttendanceStatus.ABSENT)
                .build();
        LeaveRequest leave = LeaveRequest.builder()
                .id(3L)
                .employee(employee)
                .startDate(leaveDate)
                .endDate(leaveDate)
                .status(LeaveRequest.LeaveStatus.PENDING)
                .build();
        stubLegacyOwnership();
        when(leaveRequestRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(leave));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(12L, leaveDate))
                .thenReturn(Optional.of(absent));

        leaveService.approveLeave(3L, "manager", new LeaveDecisionRequest());

        assertEquals(Attendance.AttendanceStatus.ON_LEAVE, absent.getStatus());
        verify(attendanceRepository).save(absent);
    }

    @Test
    void legacyApprovalPreservesPresentAndHalfDayAttendance() {
        Employee employee = Employee.builder().id(12L).build();
        LocalDate presentDate = LocalDate.of(2026, 12, 24);
        LocalDate halfDayDate = presentDate.plusDays(1);
        Attendance present = Attendance.builder()
                .employee(employee)
                .attendanceDate(presentDate)
                .status(Attendance.AttendanceStatus.PRESENT)
                .build();
        Attendance halfDay = Attendance.builder()
                .employee(employee)
                .attendanceDate(halfDayDate)
                .status(Attendance.AttendanceStatus.HALF_DAY)
                .build();
        LeaveRequest leave = LeaveRequest.builder()
                .id(3L)
                .employee(employee)
                .startDate(presentDate)
                .endDate(halfDayDate)
                .status(LeaveRequest.LeaveStatus.PENDING)
                .build();
        stubLegacyOwnership();
        when(leaveRequestRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(leave));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(12L, presentDate))
                .thenReturn(Optional.of(present));
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(12L, halfDayDate))
                .thenReturn(Optional.of(halfDay));

        leaveService.approveLeave(3L, "manager", new LeaveDecisionRequest());

        assertEquals(Attendance.AttendanceStatus.PRESENT, present.getStatus());
        assertEquals(Attendance.AttendanceStatus.HALF_DAY, halfDay.getStatus());
        verify(attendanceRepository, never()).save(any(Attendance.class));
    }

    @Test
    void serviceOwnershipWritesTransactionalOutboxInsteadOfDirectAttendance() {
        Employee employee = Employee.builder().id(12L).build();
        LeaveRequest leave = LeaveRequest.builder()
                .id(3L)
                .employee(employee)
                .startDate(LocalDate.of(2026, 12, 24))
                .endDate(LocalDate.of(2026, 12, 26))
                .status(LeaveRequest.LeaveStatus.PENDING)
                .build();
        AttendanceOwnershipEpoch ownership = new AttendanceOwnershipEpoch();
        ownership.setOwnerMode(AttendanceOwnerMode.ATTENDANCE_SERVICE);
        ownership.setActiveEpoch(2L);
        when(attendanceOwnershipService.lockCurrentForLeaveApproval()).thenReturn(ownership);
        when(leaveRequestRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(leave));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        leaveService.approveLeave(3L, "manager", new LeaveDecisionRequest());

        verify(leaveAttendanceOutboxService).recordApproval(leave, 2L);
        verifyNoInteractions(attendanceRepository);
    }

    @Test
    void leaveBalanceCountsLeaveEntirelyWithinRequestedYear() {
        LeaveBalanceResponse balance = leaveBalance(2025, List.of(approvedLeave(
                LocalDate.of(2025, 3, 10), LocalDate.of(2025, 3, 12))));

        assertLeaveBalance(balance, 2025, 3);
    }

    @Test
    void leaveBalanceCountsOnlyRequestedYearForLeaveCrossingDecemberAndJanuary() {
        LeaveBalanceResponse balance = leaveBalance(2025, List.of(approvedLeave(
                LocalDate.of(2024, 12, 30), LocalDate.of(2025, 1, 2))));

        assertLeaveBalance(balance, 2025, 2);
    }

    @Test
    void leaveBalanceClampsLeaveThatBeginsBeforeRequestedYear() {
        LeaveBalanceResponse balance = leaveBalance(2025, List.of(approvedLeave(
                LocalDate.of(2024, 12, 20), LocalDate.of(2025, 1, 3))));

        assertLeaveBalance(balance, 2025, 3);
    }

    @Test
    void leaveBalanceClampsLeaveThatEndsAfterRequestedYear() {
        LeaveBalanceResponse balance = leaveBalance(2025, List.of(approvedLeave(
                LocalDate.of(2025, 12, 29), LocalDate.of(2026, 1, 4))));

        assertLeaveBalance(balance, 2025, 3);
    }

    @Test
    void leaveBalanceIsFullWhenThereIsNoApprovedLeave() {
        LeaveBalanceResponse balance = leaveBalance(2025, List.of());

        assertLeaveBalance(balance, 2025, 0);
    }

    @Test
    void leaveBalanceMergesOverlappingApprovedRanges() {
        LeaveBalanceResponse balance = leaveBalance(2026, List.of(
                approvedLeave(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 30)),
                approvedLeave(LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30))));

        assertLeaveBalance(balance, 2026, 3);
    }

    @Test
    void applyLeaveRejectsOverlapWithPendingOrApprovedLeave() {
        Employee employee = Employee.builder().id(12L).build();
        LeaveRequestDto request = LeaveRequestDto.builder()
                .startDate(LocalDate.of(2026, 12, 29))
                .endDate(LocalDate.of(2026, 12, 31))
                .reason("Overlap")
                .build();
        LeaveRequest existing = LeaveRequest.builder()
                .id(7L)
                .employee(employee)
                .startDate(LocalDate.of(2026, 12, 28))
                .endDate(LocalDate.of(2026, 12, 30))
                .status(LeaveRequest.LeaveStatus.APPROVED)
                .build();

        when(employeeRepository.findById(12L)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findOverlappingRequests(
                12L,
                List.of(LeaveRequest.LeaveStatus.PENDING, LeaveRequest.LeaveStatus.APPROVED),
                request.getStartDate(),
                request.getEndDate()))
                .thenReturn(List.of(existing));

        assertThrows(BadRequestException.class,
                () -> leaveService.applyLeave(12L, request));
        verify(leaveRequestRepository, never()).save(any(LeaveRequest.class));
        verifyNoInteractions(notificationService);
    }

    @Test
    void leaveBalanceRejectsUnknownEmployee() {
        when(employeeRepository.existsById(12L)).thenReturn(false);

        assertThrows(
                ResourceNotFoundException.class,
                () -> leaveService.getLeaveBalance(12L, 2025));

        verifyNoInteractions(leaveRequestRepository);
    }

    private LeaveBalanceResponse leaveBalance(int year, List<LeaveRequest> approvedLeaves) {
        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        when(employeeRepository.existsById(12L)).thenReturn(true);
        when(leaveRequestRepository.findByEmployeeIdAndStatusOverlappingYear(
                12L, LeaveRequest.LeaveStatus.APPROVED, yearStart, yearEnd))
                .thenReturn(approvedLeaves);

        return leaveService.getLeaveBalance(12L, year);
    }

    private LeaveRequest approvedLeave(LocalDate startDate, LocalDate endDate) {
        return LeaveRequest.builder()
                .startDate(startDate)
                .endDate(endDate)
                .status(LeaveRequest.LeaveStatus.APPROVED)
                .build();
    }

    private void assertLeaveBalance(LeaveBalanceResponse balance, int year, long daysTaken) {
        assertEquals(12L, balance.getEmployeeId());
        assertEquals(year, balance.getYear());
        assertEquals(24, balance.getTotalEntitlement());
        assertEquals(daysTaken, balance.getLeavesTaken());
        assertEquals(24 - daysTaken, balance.getLeavesRemaining());
    }

    private void stubLegacyOwnership() {
        AttendanceOwnershipEpoch ownership = new AttendanceOwnershipEpoch();
        ownership.setOwnerMode(AttendanceOwnerMode.LEGACY);
        ownership.setActiveEpoch(1L);
        when(attendanceOwnershipService.lockCurrentForLeaveApproval()).thenReturn(ownership);
    }
}
