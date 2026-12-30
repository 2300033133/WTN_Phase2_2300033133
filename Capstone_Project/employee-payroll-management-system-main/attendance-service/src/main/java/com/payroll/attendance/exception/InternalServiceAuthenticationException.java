package com.payroll.attendance.exception;

public class InternalServiceAuthenticationException extends RuntimeException {

    public InternalServiceAuthenticationException() {
        super("AttendanceService internal authentication is not configured or was rejected");
    }
}
