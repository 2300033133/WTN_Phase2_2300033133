package com.payroll.notification.service;

import com.payroll.notification.messaging.PayrollGeneratedEvent;
import com.payroll.notification.persistence.NotificationDelivery;
import com.payroll.notification.persistence.NotificationDeliveryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayrollNotificationServiceTest {

    @Mock
    private NotificationDeliveryRepository deliveryRepository;

    @Mock
    private NotificationSender notificationSender;

    @Test
    void dryRunPersistsReceiptAndDoesNotCallEmailSender() {
        when(deliveryRepository.existsById(event().eventId())).thenReturn(false);

        assertTrue(notificationService(true).process(event()));

        ArgumentCaptor<NotificationDelivery> deliveryCaptor =
                ArgumentCaptor.forClass(NotificationDelivery.class);
        verify(deliveryRepository).saveAndFlush(deliveryCaptor.capture());
        assertTrue(deliveryCaptor.getValue().getStatus() == NotificationDelivery.DeliveryStatus.DRY_RUN);
        verify(notificationSender, never()).send(any());
    }

    @Test
    void duplicateIsSkippedWithoutSendingOrSavingAnotherReceipt() {
        when(deliveryRepository.existsById(event().eventId())).thenReturn(true);

        assertFalse(notificationService(false).process(event()));

        verify(deliveryRepository, never()).saveAndFlush(any());
        verify(notificationSender, never()).send(any());
    }

    @Test
    void enabledSenderRunsOnceForAnUnseenEvent() {
        when(deliveryRepository.existsById(event().eventId())).thenReturn(false, true);
        PayrollNotificationService notificationService = notificationService(false);

        assertTrue(notificationService.process(event()));
        assertFalse(notificationService.process(event()));

        verify(notificationSender).send(event());
        verify(deliveryRepository).saveAndFlush(any(NotificationDelivery.class));
    }

    private PayrollNotificationService notificationService(boolean dryRun) {
        return new PayrollNotificationService(deliveryRepository, notificationSender, dryRun);
    }

    private PayrollGeneratedEvent event() {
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
