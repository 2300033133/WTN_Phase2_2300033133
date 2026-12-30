package com.payroll.attendance.dto;

import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;

import java.time.LocalDateTime;

public record DeadLetterReplayAttemptResponse(
        String replayAttemptId,
        String deadLetterId,
        String requestId,
        String approvalRequestId,
        String replayKind,
        String originalEventId,
        String originalPayloadSha256,
        String replayEventId,
        String replayPayloadSha256,
        Long requestedByUserId,
        String requestedByUsername,
        Long approvedByUserId,
        String approvedByUsername,
        String operatorReason,
        String approvalReason,
        LocalDateTime requestedAt,
        LocalDateTime approvedAt,
        LocalDateTime completedAt,
        String outcome,
        String failureCode) {

    public static DeadLetterReplayAttemptResponse from(AttendanceEventDeadLetterReplayAttempt attempt) {
        return new DeadLetterReplayAttemptResponse(
                attempt.getReplayAttemptId(),
                attempt.getDeadLetterId(),
                attempt.getRequestId(),
                attempt.getApprovalRequestId(),
                attempt.getReplayKind(),
                attempt.getOriginalEventId(),
                attempt.getOriginalPayloadSha256(),
                attempt.getReplayEventId(),
                attempt.getReplayPayloadSha256(),
                attempt.getRequestedByUserId(),
                attempt.getRequestedByUsername(),
                attempt.getApprovedByUserId(),
                attempt.getApprovedByUsername(),
                attempt.getOperatorReason(),
                attempt.getApprovalReason(),
                attempt.getRequestedAt(),
                attempt.getApprovedAt(),
                attempt.getCompletedAt(),
                attempt.getOutcome(),
                attempt.getFailureCode());
    }
}
