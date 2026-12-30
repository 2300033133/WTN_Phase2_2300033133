package com.payroll.service;

import com.payroll.entity.LeaveRequest;
import com.payroll.entity.Payroll;

public interface NotificationService {
    void notifyLeaveApplied(LeaveRequest leave);
    void notifyLeaveDecision(LeaveRequest leave);
    void notifyPayrollGenerated(Payroll payroll);
}
