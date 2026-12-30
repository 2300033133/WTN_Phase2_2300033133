package com.payroll.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "attendance_ownership_epoch")
public class AttendanceOwnershipRecord {

    @Id
    @Column(name = "singleton_id")
    private Integer singletonId;

    @Column(name = "owner_mode", nullable = false)
    private String ownerMode;

    @Column(name = "active_epoch", nullable = false)
    private Long activeEpoch;

    protected AttendanceOwnershipRecord() {
    }

    public Integer getSingletonId() {
        return singletonId;
    }

    public String getOwnerMode() {
        return ownerMode;
    }

    public Long getActiveEpoch() {
        return activeEpoch;
    }
}
