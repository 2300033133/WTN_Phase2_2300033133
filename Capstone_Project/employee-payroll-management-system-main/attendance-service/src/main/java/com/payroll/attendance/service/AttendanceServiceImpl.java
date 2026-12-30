package com.payroll.attendance.service;

import com.payroll.attendance.dto.AttendanceResponse;
import com.payroll.attendance.dto.MonthlyAttendanceSummaryResponse;
import com.payroll.attendance.dto.PageResponse;
import com.payroll.attendance.entity.Attendance;
import com.payroll.attendance.entity.EmployeeReference;
import com.payroll.attendance.exception.BadRequestException;
import com.payroll.attendance.exception.ResourceNotFoundException;
import com.payroll.attendance.mapper.AttendanceMapper;
import com.payroll.attendance.repository.AttendanceRepository;
import com.payroll.attendance.repository.EmployeeReferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeReferenceRepository employeeRepository;
    private final AttendanceMapper attendanceMapper;
    private final AttendanceOwnershipService ownershipService;

    @Override
    @Transactional
    public AttendanceResponse checkIn(Long employeeId) {
        ownershipService.assertWriteOwnership();
        EmployeeReference employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));

        LocalDate today = LocalDate.now();
        attendanceRepository.findByEmployeeIdAndAttendanceDate(employeeId, today).ifPresent(attendance -> {
            throw new BadRequestException("Already checked in today");
        });

        Attendance attendance = Attendance.forCheckIn(employeeId, today, LocalDateTime.now());
        return attendanceMapper.toResponse(attendanceRepository.save(attendance), employee);
    }

    @Override
    @Transactional
    public AttendanceResponse checkOut(Long employeeId) {
        ownershipService.assertWriteOwnership();
        LocalDate today = LocalDate.now();
        Attendance attendance = attendanceRepository.findByEmployeeIdAndAttendanceDate(employeeId, today)
                .orElseThrow(() -> new BadRequestException("No check-in record found for today"));

        if (attendance.getCheckOutTime() != null) {
            throw new BadRequestException("Already checked out today");
        }

        attendance.setCheckOutTime(LocalDateTime.now());
        return attendanceMapper.toResponse(attendanceRepository.save(attendance));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AttendanceResponse> getHistory(Long employeeId, Pageable pageable) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }
        Page<AttendanceResponse> page = attendanceRepository.findByEmployeeId(employeeId, pageable)
                .map(attendanceMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlyAttendanceSummaryResponse getMonthlySummary(Long employeeId, int month, int year) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }

        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();

        long present = count(employeeId, start, end, Attendance.AttendanceStatus.PRESENT);
        long absent = count(employeeId, start, end, Attendance.AttendanceStatus.ABSENT);
        long halfDay = count(employeeId, start, end, Attendance.AttendanceStatus.HALF_DAY);
        long onLeave = count(employeeId, start, end, Attendance.AttendanceStatus.ON_LEAVE);

        return new MonthlyAttendanceSummaryResponse(
                employeeId,
                month,
                year,
                present,
                absent,
                halfDay,
                onLeave,
                yearMonth.lengthOfMonth());
    }

    private long count(
            Long employeeId,
            LocalDate start,
            LocalDate end,
            Attendance.AttendanceStatus status) {
        return attendanceRepository.countByEmployeeIdAndAttendanceDateBetweenAndStatus(
                employeeId, start, end, status);
    }
}
