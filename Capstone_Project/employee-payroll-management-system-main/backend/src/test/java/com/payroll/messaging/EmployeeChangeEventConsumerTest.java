package com.payroll.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class EmployeeChangeEventConsumerTest {

    private final EmployeeChangeEventProcessor processor = mock(EmployeeChangeEventProcessor.class);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final EmployeeChangeEventConsumer consumer =
            new EmployeeChangeEventConsumer(new ObjectMapper(), validator, processor);

    @Test
    void consumesValidEmployeeChangeEvent() {
        consumer.consume("""
                {"eventVersion":1,"eventId":"evt-42","eventType":"EMPLOYEE_CREATED","employeeId":42}
                """);

        verify(processor).process(new EmployeeChangedEvent(1, "evt-42", "EMPLOYEE_CREATED", 42L));
    }

    @Test
    void rejectsInvalidVersionAndEmployeeId() {
        consumer.consume("""
                {"eventVersion":2,"eventId":"evt-invalid","eventType":"EMPLOYEE_UPDATED","employeeId":-1}
                """);

        verify(processor, never()).process(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsMalformedJson() {
        consumer.consume("not-json");

        verify(processor, never()).process(org.mockito.ArgumentMatchers.any());
    }
}
