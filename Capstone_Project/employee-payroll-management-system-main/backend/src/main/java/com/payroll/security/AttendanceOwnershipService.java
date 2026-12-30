package com.payroll.security;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipAudit;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.User;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.AttendanceOwnershipAuditRepository;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import com.payroll.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AttendanceOwnershipService {

    private final AttendanceOwnershipEpochRepository repository;
    private final AttendanceOwnershipAuditRepository auditRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public AttendanceOwnershipEpoch lockCurrentForLeaveApproval() {
        AttendanceOwnershipEpoch state = repository.findCurrentForRead()
                .orElseThrow(() -> new ResourceNotFoundException("Attendance ownership state is not initialized"));
        state.validateActiveEpoch();
        return state;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void assertLegacyWriteOwnership() {
        AttendanceOwnershipEpoch state = repository.findCurrentForRead()
                .orElseThrow(() -> new ResourceNotFoundException("Attendance ownership state is not initialized"));
        if (!Integer.valueOf(1).equals(state.getSingletonId())
                || state.getOwnerMode() == null
                || state.getActiveEpoch() == null
                || state.getActiveEpoch() <= 0) {
            throw new BadRequestException("Attendance ownership state is invalid");
        }
        if (state.getOwnerMode() != AttendanceOwnerMode.LEGACY) {
            throw new BadRequestException("Backend is not the active attendance owner");
        }
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public AttendanceOwnershipAudit transitionLegacyToAttendanceService(long expectedEpoch) {
        if (expectedEpoch <= 0) {
            throw new BadRequestException("Expected attendance ownership epoch must be greater than zero");
        }
        User operator = SecurityUtil.getCurrentUser();
        Long operatorUserId = operator.getId();
        String operatorUsername = operator.getUsername();
        if (operatorUserId == null || operatorUserId <= 0 || operatorUsername == null || operatorUsername.isBlank()) {
            throw new BadRequestException("Authenticated operator identity is invalid");
        }
        AttendanceOwnershipEpoch state = repository.findCurrentForUpdate()
                .orElseThrow(() -> new ResourceNotFoundException("Attendance ownership state is not initialized"));
        state.validateActiveEpoch();
        if (state.getOwnerMode() != AttendanceOwnerMode.LEGACY || state.getActiveEpoch() != expectedEpoch) {
            throw new BadRequestException("Attendance ownership changed; refresh the expected epoch");
        }
        long previousEpoch = state.getActiveEpoch();
        long nextEpoch = Math.addExact(previousEpoch, 1);
        state.setOwnerMode(AttendanceOwnerMode.ATTENDANCE_SERVICE);
        state.setActiveEpoch(nextEpoch);
        state.validateActiveEpoch();
        repository.saveAndFlush(state);
        return auditRepository.save(new AttendanceOwnershipAudit(
                operatorUserId,
                operatorUsername,
                AttendanceOwnerMode.LEGACY,
                previousEpoch,
                AttendanceOwnerMode.ATTENDANCE_SERVICE,
                nextEpoch));
    }
}
