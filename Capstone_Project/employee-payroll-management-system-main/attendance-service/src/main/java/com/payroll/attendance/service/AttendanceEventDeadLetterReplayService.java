package com.payroll.attendance.service;

import com.payroll.attendance.dto.DeadLetterDetailResponse;
import com.payroll.attendance.dto.DeadLetterRecoveryRequest;
import com.payroll.attendance.dto.DeadLetterRecoveryResponse;
import com.payroll.attendance.dto.DeadLetterReplayAttemptResponse;
import com.payroll.attendance.dto.DeadLetterReplayRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorApprovalRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorRequest;
import com.payroll.attendance.dto.DeadLetterSummaryResponse;
import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;
import com.payroll.attendance.security.AttendancePrincipal;
import com.payroll.attendance.security.BackendLeaveReplayCoordinationClient;
import com.payroll.attendance.repository.AttendanceEventDeadLetterReplayAttemptRepository;
import com.payroll.attendance.exception.BadRequestException;
import com.payroll.attendance.exception.LeaveStatusVerificationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class AttendanceEventDeadLetterReplayService {

    private final AttendanceEventDeadLetterReplayStateService stateService;
    private final AttendanceEventDeadLetterReplayAttemptRepository attemptRepository;
    private final AttendanceEventReplayCoordinator replayCoordinator;
    private final BackendLeaveReplayCoordinationClient backendCoordinationClient;

    public AttendanceEventDeadLetterReplayService(
            AttendanceEventDeadLetterReplayStateService stateService,
            AttendanceEventDeadLetterReplayAttemptRepository attemptRepository,
            AttendanceEventReplayCoordinator replayCoordinator,
            BackendLeaveReplayCoordinationClient backendCoordinationClient) {
        this.stateService = stateService;
        this.attemptRepository = attemptRepository;
        this.replayCoordinator = replayCoordinator;
        this.backendCoordinationClient = backendCoordinationClient;
    }

    public Page<DeadLetterSummaryResponse> findOpen(Pageable pageable) {
        return stateService.findOpen(pageable).map(DeadLetterSummaryResponse::from);
    }

    public DeadLetterDetailResponse getDeadLetter(String deadLetterId) {
        var deadLetter = stateService.getDeadLetter(deadLetterId);
        return new DeadLetterDetailResponse(
                DeadLetterSummaryResponse.from(deadLetter),
                deadLetter.getRawPayload(),
                deadLetter.getFailureDetail());
    }

    public DeadLetterReplayAttemptResponse getReplayAttempt(String replayAttemptId) {
        return DeadLetterReplayAttemptResponse.from(stateService.getReplayAttempt(replayAttemptId));
    }

    public DeadLetterRecoveryResponse getRecovery(String recoveryId) {
        return DeadLetterRecoveryResponse.from(stateService.getRecovery(recoveryId));
    }

    public DeadLetterReplayAttemptResponse replay(
            String deadLetterId,
            DeadLetterReplayRequest request,
            AttendancePrincipal principal,
            String authorizationHeader) {
        AttendanceEventDeadLetterReplayStateService.ReplayClaim claim =
                stateService.claimReplay(deadLetterId, request, principal);
        if (!claim.shouldProcess()) {
            return response(claim.replayAttemptId());
        }
        return coordinate(claim, authorizationHeader);
    }

    public DeadLetterReplayAttemptResponse proposeSuccessor(
            String deadLetterId,
            DeadLetterSuccessorRequest request,
            AttendancePrincipal principal) {
        AttendanceEventDeadLetterReplayStateService.ReplayClaim proposal =
                stateService.proposeSuccessor(deadLetterId, request, principal);
        return response(proposal.replayAttemptId());
    }

    public DeadLetterReplayAttemptResponse approveSuccessor(
            String replayAttemptId,
            DeadLetterSuccessorApprovalRequest request,
            AttendancePrincipal principal,
            String authorizationHeader) {
        var existingApproval = attemptRepository.findByApprovalRequestId(request.approvalRequestId());
        if (existingApproval.isPresent()) {
            if (!existingApproval.get().getReplayAttemptId().equals(replayAttemptId)) {
                throw new BadRequestException("Approval request ID has already been used");
            }
            return response(replayAttemptId);
        }

        AttendanceEventDeadLetterReplayStateService.ReplayClaim claim =
                stateService.claimSuccessorApproval(replayAttemptId, request, principal);
        if (!claim.shouldProcess()) {
            return response(claim.replayAttemptId());
        }
        return coordinate(claim, authorizationHeader);
    }

    public DeadLetterRecoveryResponse recover(
            String deadLetterId,
            DeadLetterRecoveryRequest request,
            AttendancePrincipal principal,
            String authorizationHeader) {
        Long leaveId = stateService.getOriginalLeaveIdForRecovery(deadLetterId);
        DeadLetterRecoveryResponse recovery = DeadLetterRecoveryResponse.from(
                stateService.recover(deadLetterId, request, principal));
        try {
            var activeClaim = backendCoordinationClient.findActiveClaim(leaveId, authorizationHeader);
            if (activeClaim.isEmpty()) {
                if (recovery.replayAttemptId() != null) {
                    stateService.clearCoordinationReleasePending(recovery.replayAttemptId());
                }
                stateService.clearRecoveryCoordinationFailure(recovery.recoveryId());
                return recoveryResponse(recovery.recoveryId());
            }
            stateService.recordRecoveryCoordinationAttempt(recovery.recoveryId(), activeClaim.get());
            if (!stateService.canReleaseCoordinationClaim(deadLetterId, activeClaim.get())) {
                stateService.markRecoveryCoordinationFailure(
                        recovery.recoveryId(), "COORDINATION_STILL_ACTIVE");
                return recoveryResponse(recovery.recoveryId());
            }
            backendCoordinationClient.releaseClaim(leaveId, activeClaim.get(), authorizationHeader);
            stateService.clearCoordinationReleasePending(activeClaim.get());
            stateService.clearRecoveryCoordinationFailure(recovery.recoveryId());
        } catch (LeaveStatusVerificationException exception) {
            stateService.markRecoveryCoordinationFailure(
                    recovery.recoveryId(), "COORDINATION_RELEASE_PENDING");
        }
        return recoveryResponse(recovery.recoveryId());
    }

    private DeadLetterReplayAttemptResponse coordinate(
            AttendanceEventDeadLetterReplayStateService.ReplayClaim claim,
            String authorizationHeader) {
        try {
            replayCoordinator.process(
                    claim.replayAttemptId(),
                    claim.event(),
                    claim.rawPayload(),
                    claim.position(),
                    authorizationHeader);
        } catch (RuntimeException exception) {
            return response(claim.replayAttemptId());
        }
        try {
            backendCoordinationClient.releaseClaim(
                    claim.event().leaveId(), claim.replayAttemptId(), authorizationHeader);
            stateService.clearCoordinationReleasePending(claim.replayAttemptId());
        } catch (LeaveStatusVerificationException exception) {
            stateService.markCoordinationReleasePending(claim.replayAttemptId());
        }
        return response(claim.replayAttemptId());
    }

    private DeadLetterRecoveryResponse recoveryResponse(String recoveryId) {
        return DeadLetterRecoveryResponse.from(stateService.getRecovery(recoveryId));
    }

    private DeadLetterReplayAttemptResponse response(String replayAttemptId) {
        return DeadLetterReplayAttemptResponse.from(
                attemptRepository.findById(replayAttemptId)
                        .orElseThrow(() -> new IllegalStateException("Replay attempt was not persisted")));
    }

}
