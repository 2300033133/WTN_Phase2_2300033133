package com.payroll.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PayrollEventConsumerTest {

    @Mock
    private PayrollEventProcessor eventProcessor;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ValidatorFactory validatorFactory;
    private PayrollEventConsumer consumer;

    @BeforeEach
    void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        Validator validator = validatorFactory.getValidator();
        consumer = new PayrollEventConsumer(objectMapper, validator, eventProcessor);
    }

    @AfterEach
    void tearDown() {
        validatorFactory.close();
    }

    @Test
    void deserializesValidEventAndProcessesIt() throws Exception {
        PayrollGeneratedEvent event =
                new PayrollGeneratedEvent(
                        52L, 17L, "employee@example.com", 5, 2026, new BigDecimal("1250.75"));

        consumer.consume(objectMapper.writeValueAsString(event));

        verify(eventProcessor).process(event);
    }

    @Test
    void rejectsMalformedJsonWithoutInvokingProcessor() {
        assertDoesNotThrow(() -> consumer.consume("{invalid-json"));

        verifyNoInteractions(eventProcessor);
    }

    @Test
    void rejectsEventsWithInvalidFieldsWithoutInvokingProcessor() throws Exception {
        PayrollGeneratedEvent invalidEvent =
                new PayrollGeneratedEvent(
                        1,
                        "payroll-generated-v1-52",
                        "OtherEvent",
                        -1L,
                        17L,
                        "employee@example.com",
                        13,
                        2026,
                        new BigDecimal("-1.00"));

        assertDoesNotThrow(() -> consumer.consume(objectMapper.writeValueAsString(invalidEvent)));

        verifyNoInteractions(eventProcessor);
    }
}
