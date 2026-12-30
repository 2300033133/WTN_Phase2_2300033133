package com.payroll.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_ownership_epoch")
@Getter
@Setter
@NoArgsConstructor
public class AttendanceOwnershipEpoch {

    @Id
    @Column(name = "singleton_id")
    private Integer singletonId;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_mode", nullable = false, length = 32)
    private AttendanceOwnerMode ownerMode;

    @Column(name = "active_epoch", nullable = false)
    @Min(1)
    private Long activeEpoch;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public void validateActiveEpoch() {
        if (activeEpoch == null || activeEpoch <= 0) {
            throw new IllegalStateException("Attendance ownership epoch must be greater than zero");
        }
    }
}
