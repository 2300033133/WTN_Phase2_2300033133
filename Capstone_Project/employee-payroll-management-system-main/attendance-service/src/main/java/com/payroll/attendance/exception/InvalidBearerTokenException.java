package com.payroll.attendance.exception;

public class InvalidBearerTokenException extends RuntimeException {
    public InvalidBearerTokenException() {
        super("Bearer token is invalid");
    }
}
