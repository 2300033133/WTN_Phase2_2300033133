package com.payroll.employee.repository;

import com.payroll.employee.entity.DepartmentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<DepartmentRecord, Long> {
}
