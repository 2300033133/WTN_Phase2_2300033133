package com.payroll.attendance.dto;

import com.payroll.attendance.entity.AttendanceEventDeadLetter;

import java.time.LocalDateTime;

public record DeadLetterSummaryResponse(
        String deadLetterId,
        String eventId,
        String sourceTopic,
        int sourcePartition,
        long sourceOffset,
        String payloadSha256,
        String failureCode,
        int attemptCount,
        String status,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt) {

    public static DeadLetterSummaryResponse from(AttendanceEventDeadLetter deadLetter) {
        return new DeadLetterSummaryResponse(
                deadLetter.getDeadLetterId(),
                deadLetter.getEventId(),
                deadLetter.getSourceTopic(),
                deadLetter.getSourcePartition(),
                deadLetter.getSourceOffset(),
                deadLetter.getPayloadSha256(),
                deadLetter.getFailureCode(),
                deadLetter.getAttemptCount(),
                deadLetter.getStatus(),
                deadLetter.getCreatedAt(),
                deadLetter.getResolvedAt());
    }
}
