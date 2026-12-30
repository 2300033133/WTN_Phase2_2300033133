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
@ConditionalOnProperty(name = "app.employee.kafka.consumer.enabled", havingValue = "true")
public class EmployeeChangeEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(EmployeeChangeEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final EmployeeChangeEventProcessor eventProcessor;

    public EmployeeChangeEventConsumer(
            ObjectMapper objectMapper,
            Validator validator,
            EmployeeChangeEventProcessor eventProcessor) {
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.eventProcessor = eventProcessor;
    }

    @KafkaListener(
            topics = "${app.employee.kafka.topic}",
            groupId = "${app.employee.kafka.consumer-group}",
            autoStartup = "${app.employee.kafka.consumer.enabled:false}")
    public void consume(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Discarding empty employee change event");
            return;
        }

        EmployeeChangedEvent event;
        try {
            event = objectMapper.readValue(payload, EmployeeChangedEvent.class);
        } catch (JsonProcessingException exception) {
            log.error("Discarding malformed employee change event: {}", exception.getOriginalMessage());
            return;
        }
        if (event == null) {
            log.error("Discarding null employee change event");
            return;
        }

        Set<ConstraintViolation<EmployeeChangedEvent>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            String validationErrors = violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            log.error("Discarding invalid employee change event: {}", validationErrors);
            return;
        }
        eventProcessor.process(event);
    }
}
