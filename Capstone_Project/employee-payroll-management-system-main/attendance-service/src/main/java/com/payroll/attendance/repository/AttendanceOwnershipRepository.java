package com.payroll.attendance.repository;

import com.payroll.attendance.entity.AttendanceOwnershipRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttendanceOwnershipRepository extends Repository<AttendanceOwnershipRecord, Integer> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select ownership from AttendanceOwnershipRecord ownership where ownership.singletonId = :singletonId")
    Optional<AttendanceOwnershipRecord> findForWrite(@Param("singletonId") Integer singletonId);

    @Query("select ownership.ownerMode as ownerMode, ownership.activeEpoch as activeEpoch "
            + "from AttendanceOwnershipRecord ownership "
            + "where ownership.singletonId = :singletonId")
    Optional<OwnershipSnapshotView> findOwnershipSnapshot(@Param("singletonId") Integer singletonId);

    interface OwnershipSnapshotView {
        String getOwnerMode();

        Long getActiveEpoch();
    }
}
