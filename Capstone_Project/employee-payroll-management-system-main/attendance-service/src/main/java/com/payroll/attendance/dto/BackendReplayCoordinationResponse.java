package com.payroll.attendance.dto;

public record BackendReplayCoordinationResponse(
        Long leaveId,
        String replayAttemptId,
        String state) {
}
