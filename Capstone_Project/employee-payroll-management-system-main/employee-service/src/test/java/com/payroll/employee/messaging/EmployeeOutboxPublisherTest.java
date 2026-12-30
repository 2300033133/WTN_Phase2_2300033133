package com.payroll.employee.messaging;

import com.payroll.employee.entity.EmployeeChangeOutbox;
import com.payroll.employee.repository.EmployeeChangeOutboxRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeOutboxPublisherTest {

    @Test
    void publishesWithEmployeeKeyThenMarksOutboxEntryPublished() {
        EmployeeChangeOutboxRepository repository = mock(EmployeeChangeOutboxRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        EmployeeChangeOutbox event = event();
        when(repository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of(event));
        RecordMetadata metadata = new RecordMetadata(new TopicPartition("employee.events", 0), 1, 0, 1L, 1, 1);
        SendResult<String, String> result = new SendResult<>(
                new ProducerRecord<>("employee.events", "42", event.getPayload()), metadata);
        when(kafkaTemplate.send("employee.events", "42", event.getPayload()))
                .thenReturn(CompletableFuture.completedFuture(result));

        new EmployeeOutboxPublisher(repository, kafkaTemplate, "employee.events").publishPendingEvents();

        assertNotNull(event.getPublishedAt());
        verify(repository).save(event);
    }

    @Test
    void surfacesKafkaFailureAndLeavesOutboxEntryPendingForRetry() {
        EmployeeChangeOutboxRepository repository = mock(EmployeeChangeOutboxRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        EmployeeChangeOutbox event = event();
        when(repository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new KafkaException("broker unavailable"));
        when(kafkaTemplate.send("employee.events", "42", event.getPayload())).thenReturn(failed);

        assertThrows(IllegalStateException.class,
                () -> new EmployeeOutboxPublisher(repository, kafkaTemplate, "employee.events")
                        .publishPendingEvents());

        verify(repository, never()).save(event);
    }

    private EmployeeChangeOutbox event() {
        EmployeeChangeOutbox event = new EmployeeChangeOutbox();
        event.setEventId("evt-42");
        event.setEmployeeId(42L);
        event.setEventType("EMPLOYEE_CREATED");
        event.setPayload("{\"eventId\":\"evt-42\"}");
        return event;
    }
}
