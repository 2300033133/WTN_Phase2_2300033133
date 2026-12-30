package com.payroll.employee.security;

public class AuthContextUnavailableException extends RuntimeException {

    public AuthContextUnavailableException(String message) {
        super(message);
    }

    public AuthContextUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
