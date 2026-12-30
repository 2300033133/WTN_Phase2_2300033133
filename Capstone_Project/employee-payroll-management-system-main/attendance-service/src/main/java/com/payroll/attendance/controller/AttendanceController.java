package com.payroll.attendance.controller;

import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.dto.AttendanceResponse;
import com.payroll.attendance.dto.MonthlyAttendanceSummaryResponse;
import com.payroll.attendance.dto.PageResponse;
import com.payroll.attendance.security.AttendanceAccessService;
import com.payroll.attendance.service.AttendanceService;
import com.payroll.attendance.util.PageableUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
@Validated
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final AttendanceAccessService attendanceAccessService;

    @PostMapping("/check-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'EMPLOYEE')")
    public ApiResponse<AttendanceResponse> checkIn() {
        Long employeeId = attendanceAccessService.requireCurrentEmployeeId();
        return ApiResponse.success("Checked in successfully",
                attendanceService.checkIn(employeeId));
    }

    @PostMapping("/check-out")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'EMPLOYEE')")
    public ApiResponse<AttendanceResponse> checkOut() {
        Long employeeId = attendanceAccessService.requireCurrentEmployeeId();
        return ApiResponse.success("Checked out successfully",
                attendanceService.checkOut(employeeId));
    }

    @GetMapping("/history/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'EMPLOYEE')")
    public ApiResponse<PageResponse<AttendanceResponse>> getHistory(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        attendanceAccessService.assertCanAccess(employeeId);
        return ApiResponse.success("Attendance history retrieved successfully",
                attendanceService.getHistory(employeeId, PageableUtil.build(page, size)));
    }

    @GetMapping("/summary/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'EMPLOYEE')")
    public ApiResponse<MonthlyAttendanceSummaryResponse> getMonthlySummary(
            @PathVariable Long employeeId,
            @RequestParam int month,
            @RequestParam int year) {
        attendanceAccessService.assertCanAccess(employeeId);
        return ApiResponse.success("Monthly attendance summary retrieved successfully",
                attendanceService.getMonthlySummary(employeeId, month, year));
    }
}
