package com.payroll.employee.dto;

public record EmployeeChangeEvent(
        int eventVersion,
        String eventId,
        String eventType,
        Long employeeId) {

    public static final int VERSION = 1;
    public static final String CREATED = "EMPLOYEE_CREATED";
    public static final String UPDATED = "EMPLOYEE_UPDATED";
}
