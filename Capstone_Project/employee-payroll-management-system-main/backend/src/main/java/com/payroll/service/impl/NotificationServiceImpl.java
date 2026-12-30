package com.payroll.service.impl;

import com.payroll.entity.Employee;
import com.payroll.entity.LeaveRequest;
import com.payroll.entity.Payroll;
import com.payroll.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromAddress;

    @Override
    public void notifyLeaveApplied(LeaveRequest leave) {
        Employee employee = leave.getEmployee();
        send(employee.getEmail(), "Leave application submitted",
                "Your leave request from " + leave.getStartDate() + " to " + leave.getEndDate()
                        + " has been submitted for approval.");
    }

    @Override
    public void notifyLeaveDecision(LeaveRequest leave) {
        Employee employee = leave.getEmployee();
        send(employee.getEmail(), "Leave request " + leave.getStatus().name().toLowerCase(),
                "Your leave request from " + leave.getStartDate() + " to " + leave.getEndDate()
                        + " was " + leave.getStatus().name().toLowerCase()
                        + (leave.getApprovedBy() != null ? " by " + leave.getApprovedBy() : "") + ".");
    }

    @Override
    public void notifyPayrollGenerated(Payroll payroll) {
        Employee employee = payroll.getEmployee();
        send(employee.getEmail(), "Payroll generated",
                "Your payroll for " + payroll.getPayMonth() + "/" + payroll.getPayYear()
                        + " has been generated. Net salary: " + payroll.getNetSalary() + ".");
    }

    private void send(String recipient, String subject, String body) {
        if (recipient == null || recipient.isBlank()) {
            log.warn("Notification was not sent because the recipient email is missing");
            return;
        }
        if (fromAddress == null || fromAddress.isBlank()) {
            log.info("Email notification to {} was skipped because MAIL_USERNAME is not configured", recipient);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("Failed to send email notification to {}", recipient, exception);
        }
    }
}
