package com.payroll.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class PayrollEventProducer {

    private static final Logger log = LoggerFactory.getLogger(PayrollEventProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public PayrollEventProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${app.kafka.topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(PayrollGeneratedEvent event) {
        if (event == null || event.payrollId() == null) {
            log.error("Cannot publish PayrollGenerated event without a payroll ID");
            return;
        }

        String key = event.payrollId().toString();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            log.error("Failed to serialize PayrollGenerated event for payrollId={}", key, exception);
            return;
        }

        try {
            kafkaTemplate.send(topic, key, payload)
                    .whenComplete((result, exception) -> {
                        if (exception != null) {
                            log.error("Failed to publish PayrollGenerated event for payrollId={}",
                                    key, exception);
                        } else {
                            log.info("Published PayrollGenerated event for payrollId={}", key);
                        }
                    });
        } catch (RuntimeException exception) {
            log.error("Failed to submit PayrollGenerated event for payrollId={}", key, exception);
        }
    }
}
