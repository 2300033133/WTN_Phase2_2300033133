package com.payroll.service;

import com.payroll.entity.LeaveAttendanceReplayCoordination;
import com.payroll.entity.LeaveRequest;
import com.payroll.dto.response.AttendanceReplayCoordinationResponse;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.LeaveAttendanceReplayCoordinationRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.security.EmployeeAuthContextResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LeaveAttendanceReplayCoordinationService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveAttendanceReplayCoordinationRepository coordinationRepository;

    @Transactional
    public AttendanceReplayCoordinationResponse claimApprovedLeave(
            Long leaveId,
            String replayAttemptId,
            EmployeeAuthContextResponse operator) {
        LeaveRequest leave = lockLeave(leaveId);
        if (leave.getStatus() != LeaveRequest.LeaveStatus.APPROVED) {
            throw new BadRequestException("Leave is not currently approved");
        }

        LeaveAttendanceReplayCoordination coordination = coordinationRepository.findForUpdate(leaveId)
                .orElseGet(() -> coordinationRepository.saveAndFlush(
                        LeaveAttendanceReplayCoordination.create(leaveId)));
        String activeAttemptId = coordination.getActiveReplayAttemptId();
        if (activeAttemptId != null && !activeAttemptId.equals(replayAttemptId)) {
            throw new BadRequestException("Another attendance replay is coordinating this leave");
        }
        coordination.claim(replayAttemptId, operator.userId(), operator.username());
        coordinationRepository.saveAndFlush(coordination);
        return new AttendanceReplayCoordinationResponse(leaveId, replayAttemptId, "ACTIVE");
    }

    @Transactional(readOnly = true)
    public AttendanceReplayCoordinationResponse getActiveClaim(Long leaveId) {
        return coordinationRepository.findById(leaveId)
                .filter(row -> row.getActiveReplayAttemptId() != null)
                .map(row -> new AttendanceReplayCoordinationResponse(
                        leaveId, row.getActiveReplayAttemptId(), "ACTIVE"))
                .orElse(null);
    }

    @Transactional
    public AttendanceReplayCoordinationResponse releaseClaim(Long leaveId, String replayAttemptId) {
        lockLeave(leaveId);
        LeaveAttendanceReplayCoordination coordination = coordinationRepository.findForUpdate(leaveId)
                .orElse(null);
        if (coordination == null || !replayAttemptId.equals(coordination.getActiveReplayAttemptId())) {
            return new AttendanceReplayCoordinationResponse(leaveId, replayAttemptId, "NOT_ACTIVE");
        }
        coordination.release(replayAttemptId);
        coordinationRepository.saveAndFlush(coordination);
        return new AttendanceReplayCoordinationResponse(leaveId, replayAttemptId, "RELEASED");
    }

    @Transactional
    public void assertLeaveCanChange(Long leaveId) {
        LeaveAttendanceReplayCoordination coordination = coordinationRepository.findForUpdate(leaveId)
                .orElse(null);
        if (coordination != null && coordination.getActiveReplayAttemptId() != null) {
            throw new BadRequestException(
                    "Leave status cannot change while attendance replay is being committed");
        }
    }

    private LeaveRequest lockLeave(Long leaveId) {
        return leaveRequestRepository.findByIdForUpdate(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));
    }
}
