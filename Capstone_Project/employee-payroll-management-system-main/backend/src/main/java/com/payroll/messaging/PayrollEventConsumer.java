package com.payroll.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "app.kafka.consumer.enabled", havingValue = "true")
public class PayrollEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PayrollEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final PayrollEventProcessor eventProcessor;

    public PayrollEventConsumer(
            ObjectMapper objectMapper,
            Validator validator,
            PayrollEventProcessor eventProcessor) {
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.eventProcessor = eventProcessor;
    }

    @KafkaListener(topics = "${app.kafka.topic}")
    public void consume(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Discarding empty PayrollGenerated event");
            return;
        }

        PayrollGeneratedEvent event;
        try {
            event = objectMapper.readValue(payload, PayrollGeneratedEvent.class);
        } catch (JsonProcessingException exception) {
            log.error("Discarding malformed PayrollGenerated event: {}", exception.getOriginalMessage());
            return;
        }

        if (event == null) {
            log.error("Discarding null PayrollGenerated event");
            return;
        }

        Set<ConstraintViolation<PayrollGeneratedEvent>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            String validationErrors = violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            log.error("Discarding invalid PayrollGenerated event: {}", validationErrors);
            return;
        }

        eventProcessor.process(event);
    }
}
