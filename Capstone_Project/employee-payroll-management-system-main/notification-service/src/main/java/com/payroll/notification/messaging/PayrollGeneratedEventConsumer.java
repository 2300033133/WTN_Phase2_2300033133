package com.payroll.notification.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.notification.service.PayrollNotificationService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class PayrollGeneratedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PayrollGeneratedEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final PayrollNotificationService notificationService;

    public PayrollGeneratedEventConsumer(
            ObjectMapper objectMapper,
            Validator validator,
            PayrollNotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.notificationService = notificationService;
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

        Set<ConstraintViolation<PayrollGeneratedEvent>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            String validationErrors = violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            log.error("Discarding invalid PayrollGenerated event: {}", validationErrors);
            return;
        }

        notificationService.process(event);
    }
}
