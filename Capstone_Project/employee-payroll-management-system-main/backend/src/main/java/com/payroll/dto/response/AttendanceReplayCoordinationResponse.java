package com.payroll.dto.response;

public record AttendanceReplayCoordinationResponse(
        Long leaveId,
        String replayAttemptId,
        String state) {
}
