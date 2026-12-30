package com.payroll.repository;

import com.payroll.entity.AttendanceOwnershipEpoch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AttendanceOwnershipEpochRepository extends JpaRepository<AttendanceOwnershipEpoch, Integer> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select epoch from AttendanceOwnershipEpoch epoch where epoch.singletonId = 1")
    Optional<AttendanceOwnershipEpoch> findCurrentForRead();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select epoch from AttendanceOwnershipEpoch epoch where epoch.singletonId = 1")
    Optional<AttendanceOwnershipEpoch> findCurrentForUpdate();
}
