package com.payroll.attendance.dto;

public record MonthlyAttendanceSummaryResponse(
        Long employeeId,
        int month,
        int year,
        long presentDays,
        long absentDays,
        long halfDays,
        long onLeaveDays,
        long totalWorkingDays) {
}
