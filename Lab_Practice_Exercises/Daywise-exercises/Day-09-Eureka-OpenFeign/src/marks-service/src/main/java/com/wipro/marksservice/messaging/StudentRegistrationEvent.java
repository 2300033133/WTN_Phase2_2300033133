package com.wipro.marksservice.messaging;

public record StudentRegistrationEvent(
        int studentId,
        String studentName,
        String department,
        String email) {

    public static final String TOPIC = "student-events";
}
