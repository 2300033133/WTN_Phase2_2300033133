package com.payroll.security;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceOwnershipServiceTest {

    @Mock
    private AttendanceOwnershipEpochRepository repository;
    @InjectMocks
    private AttendanceOwnershipService service;

    @Test
    void leaveApprovalRejectsAnInvalidPersistedEpoch() {
        AttendanceOwnershipEpoch state = new AttendanceOwnershipEpoch();
        state.setSingletonId(1);
        state.setOwnerMode(AttendanceOwnerMode.LEGACY);
        state.setActiveEpoch(0L);
        when(repository.findCurrentForRead()).thenReturn(Optional.of(state));

        assertThrows(IllegalStateException.class, service::lockCurrentForLeaveApproval);
    }

    @Test
    void ownerChangeRejectsANonPositiveExpectedEpoch() {
        assertThrows(BadRequestException.class,
                () -> service.transitionLegacyToAttendanceService(0));

        verifyNoInteractions(repository);
    }

    @Test
    void legacyOwnershipAllowsBackendAttendanceWrites() {
        when(repository.findCurrentForRead()).thenReturn(Optional.of(ownership(AttendanceOwnerMode.LEGACY, 1L)));

        assertDoesNotThrow(service::assertLegacyWriteOwnership);

        verify(repository).findCurrentForRead();
    }

    @Test
    void attendanceServiceOwnershipRejectsBackendAttendanceWrites() {
        when(repository.findCurrentForRead())
                .thenReturn(Optional.of(ownership(AttendanceOwnerMode.ATTENDANCE_SERVICE, 2L)));

        assertThrows(BadRequestException.class, service::assertLegacyWriteOwnership);
    }

    @Test
    void missingOwnershipRejectsBackendAttendanceWrites() {
        when(repository.findCurrentForRead()).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, service::assertLegacyWriteOwnership);
    }

    @Test
    void invalidOwnershipRejectsBackendAttendanceWrites() {
        when(repository.findCurrentForRead()).thenReturn(Optional.of(ownership(AttendanceOwnerMode.LEGACY, 0L)));

        assertThrows(BadRequestException.class, service::assertLegacyWriteOwnership);
    }

    private AttendanceOwnershipEpoch ownership(AttendanceOwnerMode ownerMode, Long epoch) {
        AttendanceOwnershipEpoch state = new AttendanceOwnershipEpoch();
        state.setSingletonId(1);
        state.setOwnerMode(ownerMode);
        state.setActiveEpoch(epoch);
        return state;
    }
}
