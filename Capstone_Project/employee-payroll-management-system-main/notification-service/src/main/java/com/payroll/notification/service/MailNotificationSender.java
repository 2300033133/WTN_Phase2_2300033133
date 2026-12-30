package com.payroll.notification.service;

import com.payroll.notification.messaging.PayrollGeneratedEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "notification.dry-run", havingValue = "false")
public class MailNotificationSender implements NotificationSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public MailNotificationSender(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(PayrollGeneratedEvent event) {
        if (fromAddress.isBlank()) {
            throw new IllegalStateException("MAIL_USERNAME must be configured when dry-run is disabled");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(event.recipientEmail());
        message.setSubject("Payroll generated");
        message.setText("Your payroll for " + event.month() + "/" + event.year()
                + " has been generated. Net salary: " + event.netSalary() + ".");
        mailSender.send(message);
    }
}
