package com.payroll.attendance.mapper;

import com.payroll.attendance.dto.AttendanceResponse;
import com.payroll.attendance.entity.Attendance;
import com.payroll.attendance.entity.EmployeeReference;
import org.springframework.stereotype.Component;

@Component
public class AttendanceMapper {

    public AttendanceResponse toResponse(Attendance attendance) {
        return toResponse(attendance, attendance.getEmployee());
    }

    public AttendanceResponse toResponse(Attendance attendance, EmployeeReference employee) {
        return new AttendanceResponse(
                attendance.getId(),
                attendance.getEmployeeId(),
                employee.getFirstName() + " " + employee.getLastName(),
                attendance.getAttendanceDate(),
                attendance.getCheckInTime(),
                attendance.getCheckOutTime(),
                attendance.getStatus().name());
    }
}
