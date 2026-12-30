package com.payroll.service.impl;

import com.payroll.dto.request.PerformanceReviewRequest;
import com.payroll.dto.response.PageResponse;
import com.payroll.dto.response.PerformanceReviewResponse;
import com.payroll.entity.Employee;
import com.payroll.entity.PerformanceReview;
import com.payroll.exception.BadRequestException;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.PerformanceReviewRepository;
import com.payroll.service.PerformanceReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PerformanceReviewServiceImpl implements PerformanceReviewService {

    private final EmployeeRepository employeeRepository;
    private final PerformanceReviewRepository performanceReviewRepository;

    @Override
    @Transactional
    public PerformanceReviewResponse create(PerformanceReviewRequest request, String reviewerUsername) {
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new BadRequestException("Review period end cannot be before its start");
        }
        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with id: " + request.getEmployeeId()));
        PerformanceReview review = PerformanceReview.builder()
                .employee(employee)
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .rating(request.getRating())
                .managerFeedback(request.getManagerFeedback())
                .reviewerUsername(reviewerUsername)
                .build();
        return toResponse(performanceReviewRepository.save(review));
    }

    @Override
    public PageResponse<PerformanceReviewResponse> getForEmployee(Long employeeId, Pageable pageable) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }
        Page<PerformanceReviewResponse> page = performanceReviewRepository
                .findByEmployeeIdOrderByPeriodEndDesc(employeeId, pageable)
                .map(this::toResponse);
        return PageResponse.from(page);
    }

    @Override
    public PageResponse<PerformanceReviewResponse> getAll(Pageable pageable) {
        Page<PerformanceReviewResponse> page = performanceReviewRepository
                .findAllByOrderByPeriodEndDesc(pageable)
                .map(this::toResponse);
        return PageResponse.from(page);
    }

    private PerformanceReviewResponse toResponse(PerformanceReview review) {
        Employee employee = review.getEmployee();
        return PerformanceReviewResponse.builder()
                .id(review.getId())
                .employeeId(employee.getId())
                .employeeName(employee.getFirstName() + " " + employee.getLastName())
                .periodStart(review.getPeriodStart())
                .periodEnd(review.getPeriodEnd())
                .rating(review.getRating())
                .managerFeedback(review.getManagerFeedback())
                .reviewerUsername(review.getReviewerUsername())
                .createdAt(review.getCreatedAt())
                .build();
    }
}
