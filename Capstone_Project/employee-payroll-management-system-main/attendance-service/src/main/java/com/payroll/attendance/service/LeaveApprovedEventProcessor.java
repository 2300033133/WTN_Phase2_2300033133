package com.payroll.attendance.service;

import com.payroll.attendance.entity.Attendance;
import com.payroll.attendance.entity.AttendanceEventInbox;
import com.payroll.attendance.exception.InvalidLeaveApprovedEventException;
import com.payroll.attendance.messaging.AttendanceEventFailureService;
import com.payroll.attendance.messaging.KafkaRecordPosition;
import com.payroll.attendance.messaging.LeaveApprovedEvent;
import com.payroll.attendance.messaging.LeaveEventProcessingResult;
import com.payroll.attendance.messaging.PayloadSha256;
import com.payroll.attendance.repository.AttendanceEventInboxRepository;
import com.payroll.attendance.repository.AttendanceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static com.payroll.attendance.service.AttendanceOwnershipService.EventOwnershipDecision;

@Service
public class LeaveApprovedEventProcessor {

    private static final String FAILURE_EVENT_ID_CONFLICT = "EVENT_ID_PAYLOAD_CONFLICT";
    private static final String FAILURE_OWNERSHIP_MISSING = "OWNERSHIP_RECORD_MISSING";
    private static final String FAILURE_OWNERSHIP_INVALID = "OWNERSHIP_RECORD_INVALID";
    private static final String FAILURE_NOT_OWNER = "ATTENDANCE_SERVICE_NOT_OWNER";
    private static final String FAILURE_STALE_EPOCH = "OWNERSHIP_EPOCH_MISMATCH";

    private final AttendanceRepository attendanceRepository;
    private final AttendanceEventInboxRepository inboxRepository;
    private final AttendanceOwnershipService ownershipService;
    private final AttendanceEventFailureService failureService;
    private final String topic;

    public LeaveApprovedEventProcessor(
            AttendanceRepository attendanceRepository,
            AttendanceEventInboxRepository inboxRepository,
            AttendanceOwnershipService ownershipService,
            AttendanceEventFailureService failureService,
            @Value("${app.attendance.leave-event-topic:leave.approved.v1}") String topic) {
        this.attendanceRepository = attendanceRepository;
        this.inboxRepository = inboxRepository;
        this.ownershipService = ownershipService;
        this.failureService = failureService;
        this.topic = topic;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public LeaveEventProcessingResult process(
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position) {
        return process(event, rawPayload, position, true);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public LeaveEventProcessingResult processForReplay(
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position) {
        return process(event, rawPayload, position, false);
    }

    private LeaveEventProcessingResult process(
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position,
            boolean manageDeadLetter) {
        validate(event, position);
        String payloadSha256 = PayloadSha256.of(rawPayload);
        AttendanceEventInbox inbox = inboxRepository.findForUpdate(event.eventId()).orElse(null);

        if (inbox != null && !inbox.getPayloadSha256().equals(payloadSha256)) {
            if (manageDeadLetter) {
                failureService.recordHeldOrConflictingEvent(
                        event, rawPayload, position, payloadSha256,
                        FAILURE_EVENT_ID_CONFLICT, inbox.getAttemptCount());
            }
            return LeaveEventProcessingResult.CONFLICT;
        }
        if (inbox != null && AttendanceEventInbox.PROCESSED.equals(inbox.getStatus())) {
            return LeaveEventProcessingResult.DUPLICATE;
        }
        EventOwnershipDecision ownership = ownershipService.checkEventOwnership(event.ownershipEpoch());
        if (ownership != EventOwnershipDecision.ACTIVE) {
            String failureCode = ownershipFailureCode(ownership);
            if (inbox == null) {
                inbox = AttendanceEventInbox.create(event, payloadSha256);
            } else {
                inbox.beginAttempt();
            }
            inbox.markHeld(failureCode);
            inboxRepository.saveAndFlush(inbox);
            if (manageDeadLetter) {
                failureService.recordHeldOrConflictingEvent(
                        event, rawPayload, position, payloadSha256,
                        failureCode, inbox.getAttemptCount());
            }
            return LeaveEventProcessingResult.HELD;
        }

        if (inbox == null) {
            inbox = AttendanceEventInbox.create(event, payloadSha256);
        } else {
            inbox.beginAttempt();
        }
        inboxRepository.saveAndFlush(inbox);

        for (LocalDate day = event.startDate(); !day.isAfter(event.endDate()); day = day.plusDays(1)) {
            Attendance attendance = attendanceRepository
                    .findForLeaveEventUpdate(event.employeeId(), day)
                    .orElse(null);
            if (attendance == null) {
                attendanceRepository.saveAndFlush(Attendance.forOnLeave(event.employeeId(), day));
            } else {
                attendance.markOnLeaveIfAbsent();
                attendanceRepository.saveAndFlush(attendance);
            }
        }

        inbox.markProcessed(LocalDateTime.now());
        inboxRepository.save(inbox);
        if (manageDeadLetter) {
            failureService.markResolved(event.eventId(), payloadSha256);
        }
        return LeaveEventProcessingResult.PROCESSED;
    }

    private void validate(LeaveApprovedEvent event, KafkaRecordPosition position) {
        if (event == null
                || position == null
                || !topic.equals(position.topic())
                || event.schemaVersion() != LeaveApprovedEvent.SUPPORTED_SCHEMA_VERSION
                || !LeaveApprovedEvent.EVENT_TYPE.equals(event.eventType())
                || !isValidUuid(event.eventId())
                || event.ownershipEpoch() <= 0
                || event.leaveId() == null
                || event.leaveId() <= 0
                || event.employeeId() == null
                || event.employeeId() <= 0
                || event.startDate() == null
                || event.endDate() == null
                || event.endDate().isBefore(event.startDate())
                || event.approvedAt() == null) {
            throw new InvalidLeaveApprovedEventException("Invalid leave-approved event");
        }
    }

    private boolean isValidUuid(String value) {
        if (value == null) {
            return false;
        }
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String ownershipFailureCode(EventOwnershipDecision decision) {
        return switch (decision) {
            case MISSING -> FAILURE_OWNERSHIP_MISSING;
            case INVALID -> FAILURE_OWNERSHIP_INVALID;
            case NOT_OWNER -> FAILURE_NOT_OWNER;
            case STALE_EPOCH -> FAILURE_STALE_EPOCH;
            case ACTIVE -> throw new IllegalArgumentException("Active ownership has no failure code");
        };
    }
}
