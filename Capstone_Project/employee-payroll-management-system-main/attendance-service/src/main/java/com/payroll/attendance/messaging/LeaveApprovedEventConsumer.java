package com.payroll.attendance.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.exception.InvalidLeaveApprovedEventException;
import com.payroll.attendance.service.LeaveApprovedEventProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class LeaveApprovedEventConsumer {

    private static final Logger LOGGER = LoggerFactory.getLogger(LeaveApprovedEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final LeaveApprovedEventProcessor processor;
    private final AttendanceEventFailureService failureService;

    public LeaveApprovedEventConsumer(
            ObjectMapper objectMapper,
            LeaveApprovedEventProcessor processor,
            AttendanceEventFailureService failureService) {
        this.objectMapper = objectMapper;
        this.processor = processor;
        this.failureService = failureService;
    }

    @KafkaListener(
            topics = "${app.attendance.leave-event-topic:leave.approved.v1}",
            groupId = "${app.attendance.leave-event-consumer-group:attendance-service-leave-events}",
            containerFactory = "attendanceLeaveEventListenerContainerFactory",
            autoStartup = "${app.attendance.kafka-consumer-enabled:false}")
    public void consume(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        String rawPayload = record.value();
        LeaveApprovedEvent event = deserialize(rawPayload);
        KafkaRecordPosition position = new KafkaRecordPosition(
                record.topic(), record.partition(), record.offset());
        String payloadSha256 = PayloadSha256.of(rawPayload);

        try {
            LeaveEventProcessingResult result = processor.process(event, rawPayload, position);
            LOGGER.info("Leave-approved event handled result={}", result);
            acknowledgment.acknowledge();
        } catch (RuntimeException exception) {
            if (!(exception instanceof InvalidLeaveApprovedEventException)) {
                failureService.recordRetryableFailure(
                        event,
                        payloadSha256,
                        safeFailureCode(exception));
            }
            throw exception;
        }
    }

    private LeaveApprovedEvent deserialize(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new InvalidLeaveApprovedEventException("Invalid leave-approved event payload");
        }
        try {
            return objectMapper.readValue(rawPayload, LeaveApprovedEvent.class);
        } catch (JsonProcessingException exception) {
            throw new InvalidLeaveApprovedEventException("Invalid leave-approved event payload");
        }
    }

    private String safeFailureCode(RuntimeException exception) {
        if (exception instanceof InvalidLeaveApprovedEventException) {
            return "INVALID_EVENT";
        }
        if (exception instanceof org.springframework.dao.DataAccessException) {
            return "DATABASE_FAILURE";
        }
        return "PROCESSING_FAILURE";
    }
}
