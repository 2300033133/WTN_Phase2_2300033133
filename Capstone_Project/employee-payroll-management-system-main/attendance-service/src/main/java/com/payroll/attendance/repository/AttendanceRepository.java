package com.payroll.attendance.repository;

import com.payroll.attendance.entity.Attendance;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByEmployeeIdAndAttendanceDate(Long employeeId, LocalDate attendanceDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select attendance from Attendance attendance
            where attendance.employeeId = :employeeId
              and attendance.attendanceDate = :attendanceDate
            """)
    Optional<Attendance> findForLeaveEventUpdate(
            @Param("employeeId") Long employeeId,
            @Param("attendanceDate") LocalDate attendanceDate);

    Page<Attendance> findByEmployeeId(Long employeeId, Pageable pageable);

    long countByEmployeeIdAndAttendanceDateBetweenAndStatus(
            Long employeeId,
            LocalDate start,
            LocalDate end,
            Attendance.AttendanceStatus status);
}
