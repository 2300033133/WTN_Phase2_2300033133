package com.payroll.department.repository;

import com.payroll.department.entity.DepartmentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<DepartmentRecord, Long> {

    Optional<DepartmentRecord> findByName(String name);

    boolean existsByName(String name);
}
