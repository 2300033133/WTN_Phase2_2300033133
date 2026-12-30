package com.payroll.messaging;

import com.payroll.service.LeaveAttendanceOutboxRelayService;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@ConditionalOnProperty(name = "app.leave-attendance.outbox-relay-enabled", havingValue = "true")
public class LeaveAttendanceOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(LeaveAttendanceOutboxPublisher.class);

    private final LeaveAttendanceOutboxRelayService relayService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public LeaveAttendanceOutboxPublisher(
            LeaveAttendanceOutboxRelayService relayService,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${app.leave-attendance.topic}") String topic) {
        this.relayService = relayService;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${app.leave-attendance.outbox-poll-ms:1000}")
    public void publishDueEvents() {
        for (ClaimedLeaveAttendanceEvent event : relayService.claimDueEvents()) {
            if (!relayService.isCurrentEpoch(event.ownershipEpoch())) {
                relayService.markHeld(event.eventId(), "Ownership epoch is no longer active");
                continue;
            }
            publish(event);
        }
    }

    private void publish(ClaimedLeaveAttendanceEvent event) {
        try {
            RecordMetadata metadata = kafkaTemplate.send(
                            topic,
                            String.valueOf(event.employeeId()),
                            event.payload())
                    .get(10, TimeUnit.SECONDS)
                    .getRecordMetadata();
            relayService.markPublished(event.eventId());
            log.info("Published approved-leave attendance event eventId={} epoch={} partition={} offset={}",
                    event.eventId(), event.ownershipEpoch(), metadata.partition(), metadata.offset());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            relayService.markRetry(event.eventId(), event.attemptCount(), "Kafka send interrupted");
            log.error("Interrupted while publishing approved-leave attendance event eventId={}", event.eventId());
        } catch (ExecutionException | TimeoutException exception) {
            relayService.markRetry(
                    event.eventId(),
                    event.attemptCount(),
                    "Kafka send failed: " + exception.getClass().getSimpleName());
            log.error("Failed to publish approved-leave attendance event eventId={} failureType={}",
                    event.eventId(), exception.getClass().getSimpleName());
        } catch (RuntimeException exception) {
            relayService.markRetry(
                    event.eventId(),
                    event.attemptCount(),
                    "Kafka send failed: " + exception.getClass().getSimpleName());
            log.error("Failed to publish approved-leave attendance event eventId={} failureType={}",
                    event.eventId(), exception.getClass().getSimpleName());
        }
    }
}
