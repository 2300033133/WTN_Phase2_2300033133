package com.wipro.marksservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class StudentRegistrationListener {

    private static final Logger logger = LoggerFactory.getLogger(StudentRegistrationListener.class);

    private final ObjectMapper objectMapper;

    public StudentRegistrationListener(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = StudentRegistrationEvent.TOPIC)
    public void receiveRegistration(String payload) {
        try {
            StudentRegistrationEvent event = objectMapper.readValue(payload, StudentRegistrationEvent.class);
            logger.info("Received student registration: studentId={}, studentName={}",
                    event.studentId(), event.studentName());
        } catch (JsonProcessingException exception) {
            logger.error("Unable to read student registration event: {}", payload, exception);
            throw new IllegalArgumentException("Invalid student registration event", exception);
        }
    }
}
