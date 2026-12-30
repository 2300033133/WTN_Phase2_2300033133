package com.payroll.attendance.repository;

import com.payroll.attendance.entity.AttendanceEventInbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttendanceEventInboxRepository extends JpaRepository<AttendanceEventInbox, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select inbox from AttendanceEventInbox inbox where inbox.eventId = :eventId")
    Optional<AttendanceEventInbox> findForUpdate(@Param("eventId") String eventId);
}
