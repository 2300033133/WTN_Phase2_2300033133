package com.payroll.notification.service;

import com.payroll.notification.messaging.PayrollGeneratedEvent;

public interface NotificationSender {

    void send(PayrollGeneratedEvent event);
}
