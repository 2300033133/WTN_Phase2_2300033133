package com.payroll.notification.service;

import com.payroll.notification.messaging.PayrollGeneratedEvent;
import com.payroll.notification.persistence.NotificationDelivery;
import com.payroll.notification.persistence.NotificationDeliveryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class PayrollNotificationService {

    private static final Logger log = LoggerFactory.getLogger(PayrollNotificationService.class);

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationSender notificationSender;
    private final boolean dryRun;

    public PayrollNotificationService(
            NotificationDeliveryRepository deliveryRepository,
            NotificationSender notificationSender,
            @Value("${notification.dry-run:true}") boolean dryRun) {
        this.deliveryRepository = deliveryRepository;
        this.notificationSender = notificationSender;
        this.dryRun = dryRun;
    }

    @Transactional
    public boolean process(PayrollGeneratedEvent event) {
        if (deliveryRepository.existsById(event.eventId())) {
            log.info("Skipping duplicate payroll notification eventId={}", event.eventId());
            return false;
        }

        NotificationDelivery delivery = NotificationDelivery.builder()
                .eventId(event.eventId())
                .payrollId(event.payrollId())
                .employeeId(event.employeeId())
                .status(dryRun
                        ? NotificationDelivery.DeliveryStatus.DRY_RUN
                        : NotificationDelivery.DeliveryStatus.SENT)
                .processedAt(Instant.now())
                .build();
        deliveryRepository.saveAndFlush(delivery);

        if (dryRun) {
            log.info(
                    "Dry-run payroll notification eventId={}, payrollId={}, employeeId={}, recipient={}, month={}, year={}",
                    event.eventId(),
                    event.payrollId(),
                    event.employeeId(),
                    maskEmail(event.recipientEmail()),
                    event.month(),
                    event.year());
        } else {
            notificationSender.send(event);
            log.info("Sent payroll notification eventId={}", event.eventId());
        }
        return true;
    }

    private String maskEmail(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return "***";
        }
        return "***" + email.substring(atIndex);
    }
}
