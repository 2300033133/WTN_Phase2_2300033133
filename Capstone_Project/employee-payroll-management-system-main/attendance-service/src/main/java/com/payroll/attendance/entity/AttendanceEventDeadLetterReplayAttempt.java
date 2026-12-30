package com.payroll.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "attendance_event_dead_letter_replay_attempt",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_attendance_dead_letter_replay_request",
                        columnNames = "request_id"),
                @UniqueConstraint(
                        name = "uq_attendance_dead_letter_replay_approval_request",
                        columnNames = "approval_request_id")
        })
public class AttendanceEventDeadLetterReplayAttempt {

    public static final String REPLAY = "REPLAY";
    public static final String SUCCESSOR = "SUCCESSOR";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String PENDING_APPROVAL = "PENDING_APPROVAL";

    @Id
    @Column(name = "replay_attempt_id", length = 36, nullable = false)
    private String replayAttemptId;

    @Column(name = "dead_letter_id", length = 36, nullable = false)
    private String deadLetterId;

    @Column(name = "request_id", length = 36, nullable = false)
    private String requestId;

    @Column(name = "approval_request_id", length = 36)
    private String approvalRequestId;

    @Column(name = "replay_kind", length = 16, nullable = false)
    private String replayKind;

    @Column(name = "original_event_id", length = 36)
    private String originalEventId;

    @Column(name = "original_payload_sha256", length = 64, nullable = false)
    private String originalPayloadSha256;

    @Column(name = "replay_event_id", length = 36)
    private String replayEventId;

    @Column(name = "replay_payload_sha256", length = 64)
    private String replayPayloadSha256;

    @Lob
    @Column(name = "replay_payload", columnDefinition = "longtext")
    private String replayPayload;

    @Column(name = "requested_by_user_id", nullable = false)
    private Long requestedByUserId;

    @Column(name = "requested_by_username", length = 120, nullable = false)
    private String requestedByUsername;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_username", length = 120)
    private String approvedByUsername;

    @Column(name = "operator_reason", length = 255, nullable = false)
    private String operatorReason;

    @Column(name = "approval_reason", length = 255)
    private String approvalReason;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "outcome", length = 32, nullable = false)
    private String outcome;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    protected AttendanceEventDeadLetterReplayAttempt() {
    }

    public static AttendanceEventDeadLetterReplayAttempt create(
            AttendanceEventDeadLetter deadLetter,
            String requestId,
            String replayKind,
            String replayEventId,
            String replayPayloadSha256,
            String replayPayload,
            AttendancePrincipalSnapshot operator,
            String operatorReason,
            String outcome) {
        AttendanceEventDeadLetterReplayAttempt attempt = new AttendanceEventDeadLetterReplayAttempt();
        attempt.replayAttemptId = UUID.randomUUID().toString();
        attempt.deadLetterId = deadLetter.getDeadLetterId();
        attempt.requestId = requestId;
        attempt.replayKind = replayKind;
        attempt.originalEventId = deadLetter.getEventId();
        attempt.originalPayloadSha256 = deadLetter.getPayloadSha256();
        attempt.replayEventId = replayEventId;
        attempt.replayPayloadSha256 = replayPayloadSha256;
        attempt.replayPayload = replayPayload;
        attempt.requestedByUserId = operator.userId();
        attempt.requestedByUsername = operator.username();
        attempt.operatorReason = operatorReason;
        attempt.outcome = outcome;
        attempt.requestedAt = LocalDateTime.now();
        return attempt;
    }

    public String getReplayAttemptId() {
        return replayAttemptId;
    }

    public String getDeadLetterId() {
        return deadLetterId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getApprovalRequestId() {
        return approvalRequestId;
    }

    public String getReplayKind() {
        return replayKind;
    }

    public String getOriginalEventId() {
        return originalEventId;
    }

    public String getOriginalPayloadSha256() {
        return originalPayloadSha256;
    }

    public String getReplayEventId() {
        return replayEventId;
    }

    public String getReplayPayloadSha256() {
        return replayPayloadSha256;
    }

    public String getReplayPayload() {
        return replayPayload;
    }

    public Long getRequestedByUserId() {
        return requestedByUserId;
    }

    public String getRequestedByUsername() {
        return requestedByUsername;
    }

    public Long getApprovedByUserId() {
        return approvedByUserId;
    }

    public String getApprovedByUsername() {
        return approvedByUsername;
    }

    public String getOperatorReason() {
        return operatorReason;
    }

    public String getApprovalReason() {
        return approvalReason;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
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

    public void markApproved(String approvalRequestId, AttendancePrincipalSnapshot approver, String reason) {
        this.approvalRequestId = approvalRequestId;
        this.approvedByUserId = approver.userId();
        this.approvedByUsername = approver.username();
        this.approvalReason = reason;
        this.approvedAt = LocalDateTime.now();
        this.outcome = IN_PROGRESS;
    }

    public void rejectApproval(
            String approvalRequestId,
            AttendancePrincipalSnapshot approver,
            String reason,
            String outcome,
            String failureCode) {
        this.approvalRequestId = approvalRequestId;
        this.approvedByUserId = approver.userId();
        this.approvedByUsername = approver.username();
        this.approvalReason = reason;
        this.approvedAt = LocalDateTime.now();
        complete(outcome, failureCode);
    }

    public void complete(String outcome, String failureCode) {
        this.outcome = outcome;
        this.failureCode = failureCode;
        this.completedAt = LocalDateTime.now();
    }

    public void markCoordinationReleasePending() {
        this.failureCode = "COORDINATION_RELEASE_PENDING";
    }

    public void clearFailureCode() {
        this.failureCode = null;
    }

    @PrePersist
    void onCreate() {
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }

    public record AttendancePrincipalSnapshot(Long userId, String username) {
    }
}
