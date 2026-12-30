package com.payroll.attendance.dto;

public record DeadLetterDetailResponse(
        DeadLetterSummaryResponse deadLetter,
        String rawPayload,
        String failureDetail) {
}
