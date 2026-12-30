package com.payroll.attendance.dto;

import com.payroll.attendance.entity.AttendanceEventDeadLetterRecovery;

import java.time.LocalDateTime;

public record DeadLetterRecoveryResponse(
        String recoveryId,
        String deadLetterId,
        String replayAttemptId,
        String requestId,
        String originalEventId,
        String originalPayloadSha256,
        String checkedEventId,
        String checkedPayloadSha256,
        String originalInboxStatus,
        String inboxStatus,
        Long requestedByUserId,
        String requestedByUsername,
        String operatorReason,
        LocalDateTime requestedAt,
        LocalDateTime completedAt,
        String outcome,
        String failureCode) {

    public static DeadLetterRecoveryResponse from(AttendanceEventDeadLetterRecovery recovery) {
        return new DeadLetterRecoveryResponse(
                recovery.getRecoveryId(),
                recovery.getDeadLetterId(),
                recovery.getReplayAttemptId(),
                recovery.getRequestId(),
                recovery.getOriginalEventId(),
                recovery.getOriginalPayloadSha256(),
                recovery.getCheckedEventId(),
                recovery.getCheckedPayloadSha256(),
                recovery.getOriginalInboxStatus(),
                recovery.getInboxStatus(),
                recovery.getRequestedByUserId(),
                recovery.getRequestedByUsername(),
                recovery.getOperatorReason(),
                recovery.getRequestedAt(),
                recovery.getCompletedAt(),
                recovery.getOutcome(),
                recovery.getFailureCode());
    }
}
