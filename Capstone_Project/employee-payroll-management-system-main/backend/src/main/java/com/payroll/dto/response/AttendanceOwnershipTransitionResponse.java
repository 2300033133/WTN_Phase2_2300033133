package com.payroll.dto.response;

import com.payroll.entity.AttendanceOwnerMode;

import java.time.LocalDateTime;

public record AttendanceOwnershipTransitionResponse(
        AttendanceOwnerMode previousOwner,
        long previousEpoch,
        AttendanceOwnerMode newOwner,
        long newEpoch,
        LocalDateTime transitionedAt) {
}
