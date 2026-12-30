package com.payroll.employee.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.employee.dto.EmployeeChangeEvent;
import com.payroll.employee.entity.EmployeeChangeOutbox;
import com.payroll.employee.repository.EmployeeChangeOutboxRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class EmployeeOutboxService {

    private final EmployeeChangeOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public EmployeeOutboxService(
            EmployeeChangeOutboxRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    public void recordEmployeeChange(Long employeeId, String eventType) {
        String eventId = UUID.randomUUID().toString();
        EmployeeChangeEvent event = new EmployeeChangeEvent(
                EmployeeChangeEvent.VERSION,
                eventId,
                eventType,
                employeeId);
        try {
            EmployeeChangeOutbox outbox = new EmployeeChangeOutbox();
            outbox.setEventId(eventId);
            outbox.setEmployeeId(employeeId);
            outbox.setEventType(eventType);
            outbox.setPayload(objectMapper.writeValueAsString(event));
            outboxRepository.save(outbox);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize employee change event", exception);
        }
    }
}
