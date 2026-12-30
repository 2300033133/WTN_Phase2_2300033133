package com.payroll.attendance.exception;

public class AuthContextUnavailableException extends RuntimeException {
    public AuthContextUnavailableException() {
        super("Authentication validation service is unavailable");
    }
}
