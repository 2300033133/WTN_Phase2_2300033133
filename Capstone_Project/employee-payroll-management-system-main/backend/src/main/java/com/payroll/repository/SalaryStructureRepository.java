package com.payroll.repository;

import com.payroll.entity.SalaryStructure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SalaryStructureRepository extends JpaRepository<SalaryStructure, Long> {

    Optional<SalaryStructure> findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
            Long employeeId, LocalDate effectiveDate);

    Optional<SalaryStructure> findFirstByEmployeeIdOrderByEffectiveFromDesc(Long employeeId);

    Optional<SalaryStructure> findByEmployeeIdAndEffectiveFrom(Long employeeId, LocalDate effectiveFrom);

    List<SalaryStructure> findByEmployeeIdOrderByEffectiveFromDesc(Long employeeId);
}
