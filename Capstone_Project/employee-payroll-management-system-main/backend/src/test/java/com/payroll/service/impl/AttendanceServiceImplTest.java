package com.payroll.service.impl;

import com.payroll.dto.response.AttendanceResponse;
import com.payroll.entity.Attendance;
import com.payroll.entity.Employee;
import com.payroll.exception.BadRequestException;
import com.payroll.mapper.AttendanceMapper;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.security.AttendanceOwnershipService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceImplTest {

    @Mock
    private AttendanceRepository attendanceRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private AttendanceMapper attendanceMapper;
    @Mock
    private AttendanceOwnershipService attendanceOwnershipService;
    @InjectMocks
    private AttendanceServiceImpl attendanceService;

    @Test
    void checkInSucceedsWhenLegacyOwnershipIsAllowed() {
        Employee employee = employee();
        AttendanceResponse response = AttendanceResponse.builder().employeeId(employee.getId()).build();
        when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(eq(employee.getId()), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(attendanceRepository.save(any(Attendance.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(attendanceMapper.toResponse(any(Attendance.class))).thenReturn(response);

        assertSame(response, attendanceService.checkIn(employee.getId()));

        verify(attendanceOwnershipService).assertLegacyWriteOwnership();
        verify(attendanceRepository).save(any(Attendance.class));
    }

    @Test
    void checkOutSucceedsWhenLegacyOwnershipIsAllowed() {
        Employee employee = employee();
        Attendance attendance = Attendance.builder()
                .employee(employee)
                .attendanceDate(LocalDate.now())
                .status(Attendance.AttendanceStatus.PRESENT)
                .build();
        AttendanceResponse response = AttendanceResponse.builder().employeeId(employee.getId()).build();
        when(attendanceRepository.findByEmployeeIdAndAttendanceDate(eq(employee.getId()), any(LocalDate.class)))
                .thenReturn(Optional.of(attendance));
        when(attendanceRepository.save(attendance)).thenReturn(attendance);
        when(attendanceMapper.toResponse(attendance)).thenReturn(response);

        assertSame(response, attendanceService.checkOut(employee.getId()));

        verify(attendanceOwnershipService).assertLegacyWriteOwnership();
        verify(attendanceRepository).save(attendance);
    }

    @Test
    void checkInAndCheckOutRejectWritesWhenLegacyOwnershipIsDenied() {
        doThrow(new BadRequestException("Backend is not the active attendance owner"))
                .when(attendanceOwnershipService).assertLegacyWriteOwnership();

        assertThrows(BadRequestException.class, () -> attendanceService.checkIn(1L));
        assertThrows(BadRequestException.class, () -> attendanceService.checkOut(1L));

        verifyNoInteractions(employeeRepository, attendanceRepository, attendanceMapper);
    }

    private Employee employee() {
        return Employee.builder()
                .id(17L)
                .firstName("Test")
                .lastName("Worker")
                .build();
    }
}
