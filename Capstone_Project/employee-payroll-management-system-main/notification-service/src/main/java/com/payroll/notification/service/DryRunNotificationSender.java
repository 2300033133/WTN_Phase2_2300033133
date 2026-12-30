package com.payroll.notification.service;

import com.payroll.notification.messaging.PayrollGeneratedEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "notification.dry-run", havingValue = "true", matchIfMissing = true)
public class DryRunNotificationSender implements NotificationSender {

    @Override
    public void send(PayrollGeneratedEvent event) {
        throw new IllegalStateException("Dry-run mode must never invoke an email sender");
    }
}
