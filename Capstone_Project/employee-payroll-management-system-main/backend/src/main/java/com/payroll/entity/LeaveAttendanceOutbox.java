package com.payroll.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "leave_attendance_outbox",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_leave_attendance_approval",
                columnNames = {"leave_id", "event_type", "schema_version"}))
@Getter
@Setter
@NoArgsConstructor
public class LeaveAttendanceOutbox {

    @Id
    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "leave_id", nullable = false)
    private Long leaveId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "schema_version", nullable = false)
    private short schemaVersion;

    @Column(name = "ownership_epoch", nullable = false)
    private Long ownershipEpoch;

    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Column(nullable = false, length = 24)
    private String status = "PENDING";

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(name = "claimed_until")
    private LocalDateTime claimedUntil;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;
}
