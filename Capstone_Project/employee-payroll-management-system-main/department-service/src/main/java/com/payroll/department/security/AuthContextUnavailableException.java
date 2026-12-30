package com.payroll.department.security;

public class AuthContextUnavailableException extends RuntimeException {

    public AuthContextUnavailableException(String message) {
        super(message);
    }

    public AuthContextUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
