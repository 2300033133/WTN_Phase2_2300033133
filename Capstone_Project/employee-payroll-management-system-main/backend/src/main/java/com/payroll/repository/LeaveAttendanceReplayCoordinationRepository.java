package com.payroll.repository;

import com.payroll.entity.LeaveAttendanceReplayCoordination;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LeaveAttendanceReplayCoordinationRepository
        extends JpaRepository<LeaveAttendanceReplayCoordination, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select coordination from LeaveAttendanceReplayCoordination coordination "
            + "where coordination.leaveId = :leaveId")
    Optional<LeaveAttendanceReplayCoordination> findForUpdate(@Param("leaveId") Long leaveId);
}
