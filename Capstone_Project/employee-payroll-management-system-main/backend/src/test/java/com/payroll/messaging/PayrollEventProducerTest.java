package com.payroll.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.common.KafkaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayrollEventProducerTest {

    private static final String TOPIC = "payroll.events";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private PayrollEventProducer producer;

    @BeforeEach
    void setUp() {
        producer = new PayrollEventProducer(kafkaTemplate, objectMapper, TOPIC);
    }

    @Test
    void publishesJsonUsingPayrollIdAsMessageKey() throws Exception {
        CompletableFuture<SendResult<String, String>> sendResult = new CompletableFuture<>();
        sendResult.complete(null);
        when(kafkaTemplate.send(eq(TOPIC), eq("52"), anyString())).thenReturn(sendResult);

        producer.publish(event());

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(TOPIC), keyCaptor.capture(), payloadCaptor.capture());
        assertEquals("52", keyCaptor.getValue());

        JsonNode payload = objectMapper.readTree(payloadCaptor.getValue());
        assertEquals(1, payload.get("eventVersion").asInt());
        assertEquals("payroll-generated-v1-52", payload.get("eventId").asText());
        assertEquals(PayrollGeneratedEvent.TYPE, payload.get("eventType").asText());
        assertEquals(52L, payload.get("payrollId").asLong());
        assertEquals(17L, payload.get("employeeId").asLong());
        assertEquals("employee@example.com", payload.get("recipientEmail").asText());
        assertEquals(5, payload.get("month").asInt());
        assertEquals(2026, payload.get("year").asInt());
        assertEquals(new BigDecimal("1250.75"), payload.get("netSalary").decimalValue());
    }

    @Test
    void asynchronousKafkaFailureIsReportedWithoutThrowingAfterCommit() {
        CompletableFuture<SendResult<String, String>> sendResult = new CompletableFuture<>();
        sendResult.completeExceptionally(new KafkaException("broker unavailable"));
        when(kafkaTemplate.send(eq(TOPIC), eq("52"), anyString())).thenReturn(sendResult);

        assertDoesNotThrow(() -> producer.publish(event()));
    }

    private PayrollGeneratedEvent event() {
        return new PayrollGeneratedEvent(
                52L, 17L, "employee@example.com", 5, 2026, new BigDecimal("1250.75"));
    }
}
