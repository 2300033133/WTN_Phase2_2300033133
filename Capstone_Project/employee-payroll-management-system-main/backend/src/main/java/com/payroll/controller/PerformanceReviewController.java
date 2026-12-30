package com.payroll.controller;

import com.payroll.dto.request.PerformanceReviewRequest;
import com.payroll.dto.response.ApiResponse;
import com.payroll.dto.response.PageResponse;
import com.payroll.dto.response.PerformanceReviewResponse;
import com.payroll.service.PerformanceReviewService;
import com.payroll.util.PageableUtil;
import com.payroll.util.SecurityUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/performance-reviews")
@RequiredArgsConstructor
@Tag(name = "Performance Reviews")
public class PerformanceReviewController {

    private final PerformanceReviewService performanceReviewService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public ResponseEntity<ApiResponse<PerformanceReviewResponse>> create(
            @Valid @RequestBody PerformanceReviewRequest request) {
        PerformanceReviewResponse response = performanceReviewService.create(
                request, SecurityUtil.getCurrentUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Performance review saved successfully", response));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<PageResponse<PerformanceReviewResponse>>> getMyReviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageableUtil.build(page, size, "periodEnd", "DESC");
        PageResponse<PerformanceReviewResponse> response =
                performanceReviewService.getForEmployee(SecurityUtil.getCurrentEmployeeId(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Performance reviews retrieved successfully", response));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public ResponseEntity<ApiResponse<PageResponse<PerformanceReviewResponse>>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = PageableUtil.build(page, size, "periodEnd", "DESC");
        return ResponseEntity.ok(ApiResponse.success(
                "Performance review report retrieved successfully", performanceReviewService.getAll(pageable)));
    }
}
