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
        name = "attendance_event_dead_letter",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_attendance_event_dead_letter_source",
                columnNames = {"source_topic", "source_partition", "source_offset"}))
public class AttendanceEventDeadLetter {

    public static final String OPEN = "OPEN";
    public static final String REPLAYING = "REPLAYING";
    public static final String RESOLVED = "RESOLVED";
    public static final String SUPERSEDED = "SUPERSEDED";

    @Id
    @Column(name = "dead_letter_id", length = 36, nullable = false)
    private String deadLetterId;

    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "source_topic", length = 249, nullable = false)
    private String sourceTopic;

    @Column(name = "source_partition", nullable = false)
    private int sourcePartition;

    @Column(name = "source_offset", nullable = false)
    private long sourceOffset;

    @Column(name = "payload_sha256", length = 64, nullable = false)
    private String payloadSha256;

    @Lob
    @Column(name = "raw_payload", nullable = false, columnDefinition = "longtext")
    private String rawPayload;

    @Column(name = "failure_code", length = 64, nullable = false)
    private String failureCode;

    @Column(name = "failure_detail", length = 255, nullable = false)
    private String failureDetail;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "status", length = 16, nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    protected AttendanceEventDeadLetter() {
    }

    public static AttendanceEventDeadLetter create(
            String eventId,
            String topic,
            int partition,
            long offset,
            String payloadSha256,
            String rawPayload,
            String failureCode,
            int attemptCount) {
        AttendanceEventDeadLetter deadLetter = new AttendanceEventDeadLetter();
        deadLetter.deadLetterId = UUID.randomUUID().toString();
        deadLetter.eventId = eventId;
        deadLetter.sourceTopic = topic;
        deadLetter.sourcePartition = partition;
        deadLetter.sourceOffset = offset;
        deadLetter.payloadSha256 = payloadSha256;
        deadLetter.rawPayload = rawPayload;
        deadLetter.failureCode = failureCode;
        deadLetter.failureDetail = failureCode;
        deadLetter.attemptCount = attemptCount;
        deadLetter.status = OPEN;
        return deadLetter;
    }

    public String getDeadLetterId() {
        return deadLetterId;
    }

    public String getEventId() {
        return eventId;
    }

    public String getSourceTopic() {
        return sourceTopic;
    }

    public int getSourcePartition() {
        return sourcePartition;
    }

    public long getSourceOffset() {
        return sourceOffset;
    }

    public String getPayloadSha256() {
        return payloadSha256;
    }

    public String getRawPayload() {
        return rawPayload;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureDetail() {
        return failureDetail;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void markReplaying() {
        status = REPLAYING;
        resolvedAt = null;
    }

    public void markOpen() {
        status = OPEN;
        resolvedAt = null;
    }

    public void markResolved(LocalDateTime now) {
        status = RESOLVED;
        resolvedAt = now;
    }

    public void markSuperseded(LocalDateTime now) {
        status = SUPERSEDED;
        resolvedAt = now;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
