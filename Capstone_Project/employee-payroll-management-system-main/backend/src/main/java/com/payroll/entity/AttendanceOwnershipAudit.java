package com.payroll.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_ownership_audit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AttendanceOwnershipAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operator_user_id", nullable = false)
    private Long operatorUserId;

    @Column(name = "operator_username", nullable = false, length = 50)
    private String operatorUsername;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_owner", nullable = false, length = 32)
    private AttendanceOwnerMode previousOwner;

    @Column(name = "previous_epoch", nullable = false)
    private Long previousEpoch;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_owner", nullable = false, length = 32)
    private AttendanceOwnerMode newOwner;

    @Column(name = "new_epoch", nullable = false)
    private Long newEpoch;

    @Column(name = "transitioned_at", nullable = false, updatable = false)
    private LocalDateTime transitionedAt;

    public AttendanceOwnershipAudit(
            Long operatorUserId,
            String operatorUsername,
            AttendanceOwnerMode previousOwner,
            long previousEpoch,
            AttendanceOwnerMode newOwner,
            long newEpoch) {
        this.operatorUserId = operatorUserId;
        this.operatorUsername = operatorUsername;
        this.previousOwner = previousOwner;
        this.previousEpoch = previousEpoch;
        this.newOwner = newOwner;
        this.newEpoch = newEpoch;
        this.transitionedAt = LocalDateTime.now();
    }
}
