package com.payroll.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.entity.LeaveAttendanceOutbox;
import com.payroll.entity.LeaveRequest;
import com.payroll.messaging.LeaveApprovedEvent;
import com.payroll.repository.LeaveAttendanceOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class LeaveAttendanceOutboxService {

    private final LeaveAttendanceOutboxRepository repository;
    private final ObjectMapper objectMapper;

    public LeaveAttendanceOutboxService(
            LeaveAttendanceOutboxRepository repository,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordApproval(LeaveRequest leave, long ownershipEpoch) {
        String eventId = UUID.randomUUID().toString();
        LeaveApprovedEvent event = new LeaveApprovedEvent(
                LeaveApprovedEvent.CURRENT_SCHEMA_VERSION,
                eventId,
                LeaveApprovedEvent.EVENT_TYPE,
                ownershipEpoch,
                leave.getId(),
                leave.getEmployee().getId(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getReviewedAt());
        try {
            LeaveAttendanceOutbox row = new LeaveAttendanceOutbox();
            row.setEventId(eventId);
            row.setLeaveId(leave.getId());
            row.setEmployeeId(leave.getEmployee().getId());
            row.setEventType(LeaveApprovedEvent.EVENT_TYPE);
            row.setSchemaVersion((short) LeaveApprovedEvent.CURRENT_SCHEMA_VERSION);
            row.setOwnershipEpoch(ownershipEpoch);
            row.setPayload(objectMapper.writeValueAsString(event));
            row.setStatus("PENDING");
            row.setNextAttemptAt(LocalDateTime.now());
            repository.save(row);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize approved leave attendance event", exception);
        }
    }
}
