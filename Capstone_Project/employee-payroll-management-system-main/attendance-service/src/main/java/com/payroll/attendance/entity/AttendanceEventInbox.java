package com.payroll.attendance.entity;

import com.payroll.attendance.messaging.LeaveApprovedEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_event_inbox")
public class AttendanceEventInbox {

    public static final String PROCESSING = "PROCESSING";
    public static final String RETRY_WAIT = "RETRY_WAIT";
    public static final String PROCESSED = "PROCESSED";
    public static final String HELD = "HELD";
    public static final String DEAD_LETTER = "DEAD_LETTER";

    @Id
    @Column(name = "event_id", length = 36, nullable = false)
    private String eventId;

    @Column(name = "payload_sha256", length = 64, nullable = false)
    private String payloadSha256;

    @Column(name = "event_type", length = 40, nullable = false)
    private String eventType;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion;

    @Column(name = "ownership_epoch", nullable = false)
    private long ownershipEpoch;

    @Column(name = "status", length = 24, nullable = false)
    private String status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "last_error", length = 255)
    private String lastError;

    protected AttendanceEventInbox() {
    }

    public static AttendanceEventInbox create(LeaveApprovedEvent event, String payloadSha256) {
        AttendanceEventInbox inbox = new AttendanceEventInbox();
        inbox.eventId = event.eventId();
        inbox.payloadSha256 = payloadSha256;
        inbox.eventType = event.eventType();
        inbox.schemaVersion = event.schemaVersion();
        inbox.ownershipEpoch = event.ownershipEpoch();
        inbox.status = PROCESSING;
        inbox.attemptCount = 1;
        inbox.receivedAt = LocalDateTime.now();
        inbox.updatedAt = inbox.receivedAt;
        return inbox;
    }

    public static AttendanceEventInbox retryWaiting(
            LeaveApprovedEvent event,
            String payloadSha256,
            String failureCode) {
        AttendanceEventInbox inbox = create(event, payloadSha256);
        inbox.status = RETRY_WAIT;
        inbox.lastError = failureCode;
        return inbox;
    }

    public String getEventId() {
        return eventId;
    }

    public String getPayloadSha256() {
        return payloadSha256;
    }

    public String getStatus() {
        return status;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void beginAttempt() {
        attemptCount++;
        status = PROCESSING;
        lastError = null;
        processedAt = null;
    }

    public void markRetryableFailure(String failureCode) {
        status = RETRY_WAIT;
        attemptCount++;
        lastError = failureCode;
        processedAt = null;
    }

    public void markProcessed(LocalDateTime now) {
        status = PROCESSED;
        lastError = null;
        processedAt = now;
    }

    public void markHeld(String failureCode) {
        status = HELD;
        lastError = failureCode;
    }

    public void markDeadLetter(String failureCode) {
        status = DEAD_LETTER;
        lastError = failureCode;
        processedAt = null;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (receivedAt == null) {
            receivedAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
