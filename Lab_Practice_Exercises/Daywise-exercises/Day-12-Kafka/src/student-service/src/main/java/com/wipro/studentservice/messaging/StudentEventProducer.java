package com.wipro.studentservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wipro.studentservice.model.Student;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class StudentEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(StudentEventProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public StudentEventProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishRegistration(Student student) {
        StudentRegistrationEvent event = new StudentRegistrationEvent(
                student.getStudentId(),
                student.getStudentName(),
                student.getDepartment(),
                student.getEmail());
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize student registration event", exception);
        }

        kafkaTemplate.send(
                StudentRegistrationEvent.TOPIC,
                Integer.toString(student.getStudentId()),
                payload).whenComplete((result, exception) -> {
                    if (exception != null) {
                        logger.error("Failed to publish student registration event for studentId={}",
                                student.getStudentId(), exception);
                    } else {
                        logger.info("Published student registration event for studentId={}",
                                student.getStudentId());
                    }
                });
    }
}
