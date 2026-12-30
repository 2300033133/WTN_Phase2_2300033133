package com.payroll.attendance.messaging;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LeaveApprovedEvent(
        int schemaVersion,
        String eventId,
        String eventType,
        long ownershipEpoch,
        Long leaveId,
        Long employeeId,
        LocalDate startDate,
        LocalDate endDate,
        LocalDateTime approvedAt) {

    public static final int SUPPORTED_SCHEMA_VERSION = 1;
    public static final String EVENT_TYPE = "LeaveApproved";
}
