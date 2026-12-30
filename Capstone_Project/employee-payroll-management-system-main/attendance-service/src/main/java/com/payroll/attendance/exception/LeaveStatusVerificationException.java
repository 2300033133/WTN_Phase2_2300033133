package com.payroll.attendance.exception;

public class LeaveStatusVerificationException extends RuntimeException {

    public LeaveStatusVerificationException() {
        super("Could not verify the current leave status");
    }
}
