package com.payroll.service.impl;

import com.payroll.dto.request.LeaveDecisionRequest;
import com.payroll.dto.request.LeaveRequestDto;
import com.payroll.dto.response.LeaveBalanceResponse;
import com.payroll.dto.response.LeaveResponse;
import com.payroll.dto.response.PageResponse;
import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.Employee;
import com.payroll.entity.LeaveRequest;
import com.payroll.entity.Attendance;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.mapper.LeaveMapper;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.service.LeaveService;
import com.payroll.service.NotificationService;
import com.payroll.service.LeaveAttendanceOutboxService;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import com.payroll.security.AttendanceOwnershipService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveServiceImpl implements LeaveService {

    private static final int ANNUAL_LEAVE_ENTITLEMENT = 24;

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveMapper leaveMapper;
    private final AttendanceRepository attendanceRepository;
    private final NotificationService notificationService;
    private final AttendanceOwnershipService attendanceOwnershipService;
    private final LeaveAttendanceOutboxService leaveAttendanceOutboxService;
    private final LeaveAttendanceReplayCoordinationService replayCoordinationService;

    @Override
    @Transactional
    public LeaveResponse applyLeave(Long employeeId, LeaveRequestDto request) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("End date cannot be before start date");
        }

        List<LeaveRequest> overlappingRequests = leaveRequestRepository.findOverlappingRequests(
                employeeId,
                List.of(LeaveRequest.LeaveStatus.PENDING, LeaveRequest.LeaveStatus.APPROVED),
                request.getStartDate(),
                request.getEndDate());
        if (!overlappingRequests.isEmpty()) {
            throw new BadRequestException("Leave request overlaps an existing pending or approved leave");
        }

        LeaveRequest leave = LeaveRequest.builder()
                .employee(employee)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .reason(request.getReason())
                .status(LeaveRequest.LeaveStatus.PENDING)
                .build();

        LeaveRequest saved = leaveRequestRepository.save(leave);
        notificationService.notifyLeaveApplied(saved);
        return leaveMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public LeaveResponse approveLeave(Long leaveId, String approverUsername, LeaveDecisionRequest request) {
        LeaveRequest leave = getPendingLeaveOrThrow(leaveId);
        var ownership = attendanceOwnershipService.lockCurrentForLeaveApproval();
        leave.setStatus(LeaveRequest.LeaveStatus.APPROVED);
        leave.setApprovedBy(approverUsername);
        leave.setReviewedAt(LocalDateTime.now());
        LeaveRequest saved = leaveRequestRepository.save(leave);
        if (ownership.getOwnerMode() == AttendanceOwnerMode.LEGACY) {
            createOnLeaveAttendance(saved);
        } else {
            leaveAttendanceOutboxService.recordApproval(saved, ownership.getActiveEpoch());
        }
        notificationService.notifyLeaveDecision(saved);
        return leaveMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public LeaveResponse rejectLeave(Long leaveId, String approverUsername, LeaveDecisionRequest request) {
        LeaveRequest leave = getPendingLeaveOrThrow(leaveId);
        leave.setStatus(LeaveRequest.LeaveStatus.REJECTED);
        leave.setApprovedBy(approverUsername);
        leave.setReviewedAt(LocalDateTime.now());
        LeaveRequest saved = leaveRequestRepository.save(leave);
        notificationService.notifyLeaveDecision(saved);
        return leaveMapper.toResponse(saved);
    }

    private void createOnLeaveAttendance(LeaveRequest leave) {
        LocalDate date = leave.getStartDate();
        while (!date.isAfter(leave.getEndDate())) {
            LocalDate attendanceDate = date;
            attendanceRepository.findByEmployeeIdAndAttendanceDate(
                    leave.getEmployee().getId(), attendanceDate).ifPresentOrElse(existing -> {
                if (existing.getStatus() == Attendance.AttendanceStatus.ABSENT) {
                    existing.setStatus(Attendance.AttendanceStatus.ON_LEAVE);
                    existing.setCheckInTime(null);
                    existing.setCheckOutTime(null);
                    attendanceRepository.save(existing);
                }
            }, () -> attendanceRepository.save(Attendance.builder()
                    .employee(leave.getEmployee())
                    .attendanceDate(attendanceDate)
                    .status(Attendance.AttendanceStatus.ON_LEAVE)
                    .build()));
            date = date.plusDays(1);
        }
    }

    private LeaveRequest getPendingLeaveOrThrow(Long leaveId) {
        LeaveRequest leave = leaveRequestRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + leaveId));
        replayCoordinationService.assertLeaveCanChange(leaveId);
        if (leave.getStatus() != LeaveRequest.LeaveStatus.PENDING) {
            throw new BadRequestException("Leave request has already been reviewed");
        }
        return leave;
    }

    @Override
    public LeaveBalanceResponse getLeaveBalance(Long employeeId, int year) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }

        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);

        List<LeaveRequest> approvedLeaves = leaveRequestRepository
                .findByEmployeeIdAndStatusOverlappingYear(
                        employeeId, LeaveRequest.LeaveStatus.APPROVED, yearStart, yearEnd);

        List<LocalDate[]> mergedRanges = new ArrayList<>();
        approvedLeaves.stream()
                .map(leave -> new LocalDate[]{
                        leave.getStartDate().isAfter(yearStart) ? leave.getStartDate() : yearStart,
                        leave.getEndDate().isBefore(yearEnd) ? leave.getEndDate() : yearEnd
                })
                .sorted(Comparator.comparing((LocalDate[] range) -> range[0]))
                .forEach(range -> {
                    if (mergedRanges.isEmpty()) {
                        mergedRanges.add(range);
                        return;
                    }
                    LocalDate[] previous = mergedRanges.get(mergedRanges.size() - 1);
                    if (!range[0].isAfter(previous[1].plusDays(1))) {
                        if (range[1].isAfter(previous[1])) {
                            previous[1] = range[1];
                        }
                    } else {
                        mergedRanges.add(range);
                    }
                });

        long daysTaken = mergedRanges.stream()
                .mapToLong(range -> ChronoUnit.DAYS.between(range[0], range[1]) + 1)
                .sum();

        return LeaveBalanceResponse.builder()
                .employeeId(employeeId)
                .year(year)
                .totalEntitlement(ANNUAL_LEAVE_ENTITLEMENT)
                .leavesTaken(daysTaken)
                .leavesRemaining(Math.max(0, ANNUAL_LEAVE_ENTITLEMENT - daysTaken))
                .build();
    }

    @Override
    public PageResponse<LeaveResponse> getLeavesForEmployee(Long employeeId, Pageable pageable) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }
        Page<LeaveResponse> page = leaveRequestRepository.findByEmployeeId(employeeId, pageable)
                .map(leaveMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    public PageResponse<LeaveResponse> getPendingLeaves(Pageable pageable) {
        Page<LeaveResponse> page = leaveRequestRepository
                .findByStatus(LeaveRequest.LeaveStatus.PENDING, pageable)
                .map(leaveMapper::toResponse);
        return PageResponse.from(page);
    }
}
