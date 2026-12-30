package com.payroll.attendance;

import com.payroll.attendance.entity.AttendanceOwnershipRecord;
import com.payroll.attendance.exception.AttendanceOwnershipException;
import com.payroll.attendance.mapper.AttendanceMapper;
import com.payroll.attendance.repository.AttendanceOwnershipRepository;
import com.payroll.attendance.repository.AttendanceRepository;
import com.payroll.attendance.repository.EmployeeReferenceRepository;
import com.payroll.attendance.service.AttendanceOwnershipService;
import com.payroll.attendance.service.AttendanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AttendanceWriteOwnershipTest {

    private final AttendanceOwnershipRepository ownershipRepository = mock(AttendanceOwnershipRepository.class);
    private final AttendanceRepository attendanceRepository = mock(AttendanceRepository.class);
    private final EmployeeReferenceRepository employeeRepository = mock(EmployeeReferenceRepository.class);
    private final AttendanceMapper attendanceMapper = mock(AttendanceMapper.class);

    private AttendanceServiceImpl attendanceService;

    @BeforeEach
    void setUp() {
        AttendanceOwnershipService ownershipService =
                new AttendanceOwnershipService(ownershipRepository, "9");
        attendanceService = new AttendanceServiceImpl(
                attendanceRepository,
                employeeRepository,
                attendanceMapper,
                ownershipService);
    }

    @Test
    void rejectsCheckInAndCheckOutWhileLegacyOwnsAttendance() {
        AttendanceOwnershipRecord record = ownership("LEGACY", 1L);
        when(ownershipRepository.findForWrite(1))
                .thenReturn(Optional.of(record));

        assertWritesRejected();
        verify(ownershipRepository, org.mockito.Mockito.times(2)).findForWrite(1);
    }

    @Test
    void rejectsCheckInAndCheckOutForStaleConfiguredEpoch() {
        AttendanceOwnershipRecord record = ownership("ATTENDANCE_SERVICE", 8L);
        when(ownershipRepository.findForWrite(1))
                .thenReturn(Optional.of(record));

        assertWritesRejected();
        verify(ownershipRepository, org.mockito.Mockito.times(2)).findForWrite(1);
    }

    @Test
    void rejectsWritesWhenTheOwnershipRecordIsMissingOrInvalid() {
        when(ownershipRepository.findForWrite(1)).thenReturn(Optional.empty());
        assertWritesRejected();

        AttendanceOwnershipRecord record = ownership("UNKNOWN", 9L);
        when(ownershipRepository.findForWrite(1))
                .thenReturn(Optional.of(record));
        assertWritesRejected();
    }

    @Test
    void rejectsWritesWhenTheOwnershipStoreIsUnavailable() {
        when(ownershipRepository.findForWrite(1))
                .thenThrow(new DataAccessResourceFailureException("test-only database failure"));

        assertWritesRejected();
    }

    @Test
    void rejectsWritesWhenTheConfiguredEpochIsMissingOrNotPositive() {
        AttendanceOwnershipService missingConfiguration =
                new AttendanceOwnershipService(ownershipRepository, "");
        AttendanceOwnershipService invalidConfiguration =
                new AttendanceOwnershipService(ownershipRepository, "0");

        assertThrows(AttendanceOwnershipException.class, missingConfiguration::assertWriteOwnership);
        assertThrows(AttendanceOwnershipException.class, invalidConfiguration::assertWriteOwnership);
        verifyNoInteractions(ownershipRepository);
    }

    private void assertWritesRejected() {
        assertThrows(AttendanceOwnershipException.class, () -> attendanceService.checkIn(1L));
        assertThrows(AttendanceOwnershipException.class, () -> attendanceService.checkOut(1L));
        verifyNoInteractions(attendanceRepository, employeeRepository, attendanceMapper);
    }

    private AttendanceOwnershipRecord ownership(String mode, long epoch) {
        AttendanceOwnershipRecord record = mock(AttendanceOwnershipRecord.class);
        when(record.getSingletonId()).thenReturn(1);
        when(record.getOwnerMode()).thenReturn(mode);
        when(record.getActiveEpoch()).thenReturn(epoch);
        return record;
    }
}
