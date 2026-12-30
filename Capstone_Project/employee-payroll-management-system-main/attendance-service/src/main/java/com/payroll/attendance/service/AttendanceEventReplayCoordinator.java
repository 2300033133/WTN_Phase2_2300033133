package com.payroll.attendance.service;

import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;
import com.payroll.attendance.exception.LeaveStatusVerificationException;
import com.payroll.attendance.messaging.KafkaRecordPosition;
import com.payroll.attendance.messaging.LeaveApprovedEvent;
import com.payroll.attendance.messaging.LeaveEventProcessingResult;
import com.payroll.attendance.security.BackendLeaveReplayCoordinationClient;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceEventReplayCoordinator {

    private final AttendanceEventDeadLetterReplayStateService stateService;
    private final BackendLeaveReplayCoordinationClient backendClient;
    private final LeaveApprovedEventProcessor processor;

    public AttendanceEventReplayCoordinator(
            AttendanceEventDeadLetterReplayStateService stateService,
            BackendLeaveReplayCoordinationClient backendClient,
            LeaveApprovedEventProcessor processor) {
        this.stateService = stateService;
        this.backendClient = backendClient;
        this.processor = processor;
    }

    @Transactional
    public AttendanceEventDeadLetterReplayAttempt process(
            String replayAttemptId,
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position,
            String authorizationHeader) {
        stateService.assertReplayAttemptCanProcess(replayAttemptId, event, rawPayload);
        try {
            backendClient.claimApprovedLeave(
                    event.leaveId(), replayAttemptId, authorizationHeader);
        } catch (LeaveStatusVerificationException exception) {
            return stateService.finishCoordinationFailure(
                    replayAttemptId, "LEAVE_STATUS_UNVERIFIED", "BACKEND_COORDINATION_FAILED");
        }

        try {
            LeaveEventProcessingResult result = processor.processForReplay(event, rawPayload, position);
            return stateService.finish(replayAttemptId, result, null);
        } catch (RuntimeException exception) {
            return stateService.finishFailure(replayAttemptId, safeFailureCode(exception));
        }
    }

    private String safeFailureCode(RuntimeException exception) {
        if (exception instanceof DataAccessException) {
            return "DATABASE_FAILURE";
        }
        if (exception instanceof com.payroll.attendance.exception.InvalidLeaveApprovedEventException) {
            return "INVALID_EVENT";
        }
        return "PROCESSING_FAILURE";
    }
}
