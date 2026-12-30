package com.payroll.attendance.repository;

import com.payroll.attendance.entity.AttendanceEventDeadLetterRecovery;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttendanceEventDeadLetterRecoveryRepository
        extends JpaRepository<AttendanceEventDeadLetterRecovery, String> {

    Optional<AttendanceEventDeadLetterRecovery> findByRequestId(String requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select recovery from AttendanceEventDeadLetterRecovery recovery "
            + "where recovery.requestId = :requestId")
    Optional<AttendanceEventDeadLetterRecovery> findForUpdateByRequestId(
            @Param("requestId") String requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select recovery from AttendanceEventDeadLetterRecovery recovery "
            + "where recovery.recoveryId = :recoveryId")
    Optional<AttendanceEventDeadLetterRecovery> findForUpdateByRecoveryId(
            @Param("recoveryId") String recoveryId);
}
