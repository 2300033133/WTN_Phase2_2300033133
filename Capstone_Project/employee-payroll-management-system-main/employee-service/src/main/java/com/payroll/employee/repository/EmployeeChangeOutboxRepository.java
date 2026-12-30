package com.payroll.employee.repository;

import com.payroll.employee.entity.EmployeeChangeOutbox;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmployeeChangeOutboxRepository extends JpaRepository<EmployeeChangeOutbox, String> {

    List<EmployeeChangeOutbox> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}
