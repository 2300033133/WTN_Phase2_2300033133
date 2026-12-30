package com.payroll.employee.messaging;

import com.payroll.employee.entity.EmployeeChangeOutbox;
import com.payroll.employee.repository.EmployeeChangeOutboxRepository;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class EmployeeOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(EmployeeOutboxPublisher.class);

    private final EmployeeChangeOutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public EmployeeOutboxPublisher(
            EmployeeChangeOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${employee.kafka.topic}") String topic) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${employee.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<EmployeeChangeOutbox> pending = outboxRepository
                .findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
        for (EmployeeChangeOutbox event : pending) {
            try {
                RecordMetadata metadata = kafkaTemplate.send(
                                topic,
                                String.valueOf(event.getEmployeeId()),
                                event.getPayload())
                        .get(10, TimeUnit.SECONDS)
                        .getRecordMetadata();
                event.setPublishedAt(LocalDateTime.now());
                outboxRepository.save(event);
                log.info("Published employee event eventId={} employeeId={} topic={} partition={} offset={}",
                        event.getEventId(), event.getEmployeeId(), topic, metadata.partition(), metadata.offset());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while publishing employee event eventId={} employeeId={}",
                        event.getEventId(), event.getEmployeeId(), exception);
                throw new IllegalStateException(
                        "Interrupted while publishing employee event " + event.getEventId(), exception);
            } catch (ExecutionException | TimeoutException exception) {
                log.error("Failed to publish employee event eventId={} employeeId={}",
                        event.getEventId(), event.getEmployeeId(), exception);
                throw new IllegalStateException(
                        "Kafka publish failed for employee event " + event.getEventId(), exception);
            } catch (RuntimeException exception) {
                log.error("Failed to publish employee event eventId={} employeeId={}",
                        event.getEventId(), event.getEmployeeId(), exception);
                throw exception;
            }
        }
    }
}
