package com.payroll.attendance.messaging;

public enum LeaveEventProcessingResult {
    PROCESSED,
    DUPLICATE,
    HELD,
    CONFLICT
}
