package com.payroll.attendance.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.entity.AttendanceEventDeadLetter;
import com.payroll.attendance.entity.AttendanceEventInbox;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRepository;
import com.payroll.attendance.repository.AttendanceEventInboxRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.time.LocalDateTime;

@Service
public class AttendanceEventFailureService {

    private final AttendanceEventInboxRepository inboxRepository;
    private final AttendanceEventDeadLetterRepository deadLetterRepository;
    private final ObjectMapper objectMapper;

    public AttendanceEventFailureService(
            AttendanceEventInboxRepository inboxRepository,
            AttendanceEventDeadLetterRepository deadLetterRepository,
            ObjectMapper objectMapper) {
        this.inboxRepository = inboxRepository;
        this.deadLetterRepository = deadLetterRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRetryableFailure(
            LeaveApprovedEvent event,
            String payloadSha256,
            String failureCode) {
        AttendanceEventInbox inbox = inboxRepository.findForUpdate(event.eventId()).orElse(null);
        if (inbox == null) {
            inboxRepository.save(AttendanceEventInbox.retryWaiting(event, payloadSha256, failureCode));
            return;
        }
        if (!inbox.getPayloadSha256().equals(payloadSha256)
                || AttendanceEventInbox.PROCESSED.equals(inbox.getStatus())) {
            return;
        }

        inbox.markRetryableFailure(failureCode);
        inboxRepository.save(inbox);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordHeldOrConflictingEvent(
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position,
            String payloadSha256,
            String failureCode,
            int attemptCount) {
        saveDeadLetter(
                event.eventId(),
                position,
                rawPayload,
                payloadSha256,
                failureCode,
                attemptCount);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void markResolved(String eventId, String payloadSha256) {
        deadLetterRepository.resolveOpenEntries(eventId, payloadSha256, LocalDateTime.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordTerminalFailure(ConsumerRecord<?, ?> record, String failureCode) {
        String rawPayload = record.value() == null ? "" : record.value().toString();
        String payloadSha256 = PayloadSha256.of(rawPayload);
        String eventId = extractValidEventId(rawPayload);
        int attemptCount = 1;

        if (eventId != null) {
            AttendanceEventInbox inbox = inboxRepository.findForUpdate(eventId).orElse(null);
            if (inbox != null && inbox.getPayloadSha256().equals(payloadSha256)) {
                attemptCount = Math.max(1, inbox.getAttemptCount());
                if (!AttendanceEventInbox.PROCESSED.equals(inbox.getStatus())) {
                    inbox.markDeadLetter(failureCode);
                    inboxRepository.save(inbox);
                }
            }
        }

        KafkaRecordPosition position = new KafkaRecordPosition(
                record.topic(), record.partition(), record.offset());
        saveDeadLetter(eventId, position, rawPayload, payloadSha256, failureCode, attemptCount);
    }

    private void saveDeadLetter(
            String eventId,
            KafkaRecordPosition position,
            String rawPayload,
            String payloadSha256,
            String failureCode,
            int attemptCount) {
        if (deadLetterRepository.existsBySourceTopicAndSourcePartitionAndSourceOffset(
                position.topic(), position.partition(), position.offset())) {
            return;
        }
        deadLetterRepository.save(AttendanceEventDeadLetter.create(
                eventId,
                position.topic(),
                position.partition(),
                position.offset(),
                payloadSha256,
                rawPayload,
                failureCode,
                attemptCount));
    }

    private String extractValidEventId(String rawPayload) {
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            JsonNode eventId = root == null ? null : root.get("eventId");
            if (eventId == null || !eventId.isTextual()) {
                return null;
            }
            String value = eventId.textValue();
            return UUID.fromString(value).toString().equalsIgnoreCase(value) ? value : null;
        } catch (JsonProcessingException exception) {
            return null;
        }
    }
}
