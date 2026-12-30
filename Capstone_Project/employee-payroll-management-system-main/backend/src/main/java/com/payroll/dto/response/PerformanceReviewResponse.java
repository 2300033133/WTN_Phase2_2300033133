package com.payroll.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class PerformanceReviewResponse {
    private Long id;
    private Long employeeId;
    private String employeeName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private int rating;
    private String managerFeedback;
    private String reviewerUsername;
    private LocalDateTime createdAt;
}
