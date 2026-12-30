package com.payroll.service;

import com.payroll.dto.request.PerformanceReviewRequest;
import com.payroll.dto.response.PageResponse;
import com.payroll.dto.response.PerformanceReviewResponse;
import org.springframework.data.domain.Pageable;

public interface PerformanceReviewService {
    PerformanceReviewResponse create(PerformanceReviewRequest request, String reviewerUsername);
    PageResponse<PerformanceReviewResponse> getForEmployee(Long employeeId, Pageable pageable);
    PageResponse<PerformanceReviewResponse> getAll(Pageable pageable);
}
