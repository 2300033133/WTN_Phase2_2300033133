package com.payroll.attendance.repository;

import com.payroll.attendance.entity.EmployeeReference;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface EmployeeReferenceRepository extends Repository<EmployeeReference, Long> {

    Optional<EmployeeReference> findById(Long id);

    boolean existsById(Long id);
}
