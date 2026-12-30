package com.payroll.department.repository;

import com.payroll.department.entity.EmployeeRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<EmployeeRecord, Long> {

    long countByDepartment_Id(Long departmentId);

    @EntityGraph(attributePaths = "department")
    Page<EmployeeRecord> findByDepartment_Id(Long departmentId, Pageable pageable);
}
