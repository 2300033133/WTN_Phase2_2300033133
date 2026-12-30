package com.payroll.attendance.entity;

import com.payroll.attendance.security.AttendancePrincipal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "attendance_event_dead_letter_recovery",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_attendance_dead_letter_recovery_request",
                columnNames = "request_id"))
public class AttendanceEventDeadLetterRecovery {

    @Id
    @Column(name = "recovery_id", length = 36, nullable = false)
    private String recoveryId;

    @Column(name = "dead_letter_id", length = 36, nullable = false)
    private String deadLetterId;

    @Column(name = "replay_attempt_id", length = 36)
    private String replayAttemptId;

    @Column(name = "request_id", length = 36, nullable = false)
    private String requestId;

    @Column(name = "original_event_id", length = 36)
    private String originalEventId;

    @Column(name = "original_payload_sha256", length = 64)
    private String originalPayloadSha256;

    @Column(name = "checked_event_id", length = 36)
    private String checkedEventId;

    @Column(name = "checked_payload_sha256", length = 64)
    private String checkedPayloadSha256;

    @Column(name = "original_inbox_status", length = 24)
    private String originalInboxStatus;

    @Column(name = "inbox_status", length = 24)
    private String inboxStatus;

    @Column(name = "requested_by_user_id", nullable = false)
    private Long requestedByUserId;

    @Column(name = "requested_by_username", length = 120, nullable = false)
    private String requestedByUsername;

    @Column(name = "operator_reason", length = 255, nullable = false)
    private String operatorReason;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "outcome", length = 32, nullable = false)
    private String outcome;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    protected AttendanceEventDeadLetterRecovery() {
    }

    public static AttendanceEventDeadLetterRecovery create(
            AttendanceEventDeadLetter deadLetter,
            AttendanceEventDeadLetterReplayAttempt attempt,
            String requestId,
            AttendancePrincipal operator,
            String reason) {
        AttendanceEventDeadLetterRecovery recovery = new AttendanceEventDeadLetterRecovery();
        recovery.recoveryId = UUID.randomUUID().toString();
        recovery.deadLetterId = deadLetter.getDeadLetterId();
        recovery.replayAttemptId = attempt == null ? null : attempt.getReplayAttemptId();
        recovery.requestId = requestId;
        recovery.originalEventId = deadLetter.getEventId();
        recovery.originalPayloadSha256 = deadLetter.getPayloadSha256();
        recovery.requestedByUserId = operator.userId();
        recovery.requestedByUsername = operator.username();
        recovery.operatorReason = reason;
        recovery.requestedAt = LocalDateTime.now();
        recovery.outcome = "IN_PROGRESS";
        return recovery;
    }

    public String getRecoveryId() {
        return recoveryId;
    }

    public String getDeadLetterId() {
        return deadLetterId;
    }

    public String getReplayAttemptId() {
        return replayAttemptId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getOriginalEventId() {
        return originalEventId;
    }

    public String getOriginalPayloadSha256() {
        return originalPayloadSha256;
    }

    public String getCheckedEventId() {
        return checkedEventId;
    }

    public String getCheckedPayloadSha256() {
        return checkedPayloadSha256;
    }

    public String getInboxStatus() {
        return inboxStatus;
    }

    public String getOriginalInboxStatus() {
        return originalInboxStatus;
    }

    public Long getRequestedByUserId() {
        return requestedByUserId;
    }

    public String getRequestedByUsername() {
        return requestedByUsername;
    }

    public String getOperatorReason() {
        return operatorReason;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public void setReplayAttemptId(String replayAttemptId) {
        this.replayAttemptId = replayAttemptId;
    }

    public void markCoordinationReleasePending(String failureCode) {
        this.failureCode = failureCode;
    }

    public void clearFailureCode() {
        this.failureCode = null;
    }

    public void recordInboxCheck(String eventId, String payloadSha256, String status) {
        checkedEventId = eventId;
        checkedPayloadSha256 = payloadSha256;
        inboxStatus = status;
    }

    public void recordOriginalInboxStatus(String status) {
        originalInboxStatus = status;
    }

    public void complete(String outcome, String failureCode) {
        this.outcome = outcome;
        this.failureCode = failureCode;
        this.completedAt = LocalDateTime.now();
    }

    @PrePersist
    void onCreate() {
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }
}
