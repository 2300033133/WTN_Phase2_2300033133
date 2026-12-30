package com.payroll.repository;

import com.payroll.entity.PerformanceReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long> {

    Page<PerformanceReview> findByEmployeeIdOrderByPeriodEndDesc(Long employeeId, Pageable pageable);

    Page<PerformanceReview> findAllByOrderByPeriodEndDesc(Pageable pageable);
}
