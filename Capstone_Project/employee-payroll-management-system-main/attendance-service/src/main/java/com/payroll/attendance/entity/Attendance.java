package com.payroll.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance")
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", insertable = false, updatable = false)
    private EmployeeReference employee;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "check_in_time")
    private LocalDateTime checkInTime;

    @Column(name = "check_out_time")
    private LocalDateTime checkOutTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendanceStatus status = AttendanceStatus.PRESENT;

    protected Attendance() {
    }

    public Long getId() {
        return id;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public EmployeeReference getEmployee() {
        return employee;
    }

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public LocalDateTime getCheckInTime() {
        return checkInTime;
    }

    public LocalDateTime getCheckOutTime() {
        return checkOutTime;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public void setCheckOutTime(LocalDateTime checkOutTime) {
        this.checkOutTime = checkOutTime;
    }

    public void markOnLeaveIfAbsent() {
        if (status == AttendanceStatus.ABSENT) {
            status = AttendanceStatus.ON_LEAVE;
            checkInTime = null;
            checkOutTime = null;
        }
    }

    public static Attendance forCheckIn(Long employeeId, LocalDate today, LocalDateTime now) {
        Attendance attendance = new Attendance();
        attendance.employeeId = employeeId;
        attendance.attendanceDate = today;
        attendance.checkInTime = now;
        attendance.status = AttendanceStatus.PRESENT;
        return attendance;
    }

    public static Attendance forOnLeave(Long employeeId, LocalDate attendanceDate) {
        Attendance attendance = new Attendance();
        attendance.employeeId = employeeId;
        attendance.attendanceDate = attendanceDate;
        attendance.status = AttendanceStatus.ON_LEAVE;
        return attendance;
    }

    public enum AttendanceStatus {
        PRESENT,
        ABSENT,
        HALF_DAY,
        ON_LEAVE
    }
}
