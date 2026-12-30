package com.payroll.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.notification.service.PayrollNotificationService;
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
class PayrollGeneratedEventConsumerTest {

    @Mock
    private PayrollNotificationService notificationService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ValidatorFactory validatorFactory;
    private PayrollGeneratedEventConsumer consumer;

    @BeforeEach
    void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        Validator validator = validatorFactory.getValidator();
        consumer = new PayrollGeneratedEventConsumer(objectMapper, validator, notificationService);
    }

    @AfterEach
    void tearDown() {
        validatorFactory.close();
    }

    @Test
    void passesVersionedContractEventForProcessing() throws Exception {
        PayrollGeneratedEvent event = validEvent();

        consumer.consume(objectMapper.writeValueAsString(event));

        verify(notificationService).process(event);
    }

    @Test
    void rejectsUnsupportedVersionAndInvalidRecipient() throws Exception {
        PayrollGeneratedEvent invalidEvent = new PayrollGeneratedEvent(
                2,
                "payroll-generated-v1-52",
                PayrollGeneratedEvent.TYPE,
                52L,
                17L,
                "not-an-email",
                5,
                2026,
                new BigDecimal("1250.75"));

        assertDoesNotThrow(() -> consumer.consume(objectMapper.writeValueAsString(invalidEvent)));

        verifyNoInteractions(notificationService);
    }

    @Test
    void rejectsMalformedJson() {
        assertDoesNotThrow(() -> consumer.consume("{invalid-json"));

        verifyNoInteractions(notificationService);
    }

    private PayrollGeneratedEvent validEvent() {
        return new PayrollGeneratedEvent(
                PayrollGeneratedEvent.VERSION,
                "payroll-generated-v1-52",
                PayrollGeneratedEvent.TYPE,
                52L,
                17L,
                "employee@example.com",
                5,
                2026,
                new BigDecimal("1250.75"));
    }
}
