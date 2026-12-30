package com.payroll.attendance.service;

import com.payroll.attendance.dto.AttendanceResponse;
import com.payroll.attendance.dto.MonthlyAttendanceSummaryResponse;
import com.payroll.attendance.dto.PageResponse;
import org.springframework.data.domain.Pageable;

public interface AttendanceService {

    AttendanceResponse checkIn(Long employeeId);

    AttendanceResponse checkOut(Long employeeId);

    PageResponse<AttendanceResponse> getHistory(Long employeeId, Pageable pageable);

    MonthlyAttendanceSummaryResponse getMonthlySummary(Long employeeId, int month, int year);
}
