package com.payroll.repository;

import com.payroll.entity.LeaveAttendanceOutbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.List;

public interface LeaveAttendanceOutboxRepository extends JpaRepository<LeaveAttendanceOutbox, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select event from LeaveAttendanceOutbox event
            where event.status in ('PENDING', 'RETRY_WAIT')
              and event.nextAttemptAt <= :now
              and (event.claimedUntil is null or event.claimedUntil <= :now)
            order by event.createdAt
            """)
    List<LeaveAttendanceOutbox> lockDueEvents(@Param("now") LocalDateTime now, Pageable pageable);
}
