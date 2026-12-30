package com.payroll.messaging;

public record ClaimedLeaveAttendanceEvent(
        String eventId,
        Long employeeId,
        long ownershipEpoch,
        int attemptCount,
        String payload) {
}
