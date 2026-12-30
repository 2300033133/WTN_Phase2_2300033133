package com.payroll.service.impl;

import com.payroll.dto.request.SalaryStructureRequest;
import com.payroll.dto.response.SalaryStructureResponse;
import com.payroll.entity.Employee;
import com.payroll.entity.SalaryStructure;
import com.payroll.exception.ResourceNotFoundException;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.SalaryStructureRepository;
import com.payroll.service.SalaryStructureService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SalaryStructureServiceImpl implements SalaryStructureService {

    private final SalaryStructureRepository salaryStructureRepository;
    private final EmployeeRepository employeeRepository;

    @Override
    @Transactional
    public SalaryStructureResponse create(SalaryStructureRequest request) {
        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with id: " + request.getEmployeeId()));

        SalaryStructure structure = salaryStructureRepository
                .findByEmployeeIdAndEffectiveFrom(employee.getId(), request.getEffectiveFrom())
                .orElseGet(() -> SalaryStructure.builder()
                        .employee(employee)
                        .effectiveFrom(request.getEffectiveFrom())
                        .build());
        structure.setBasicSalary(request.getBasicSalary());
        structure.setHra(request.getHra());
        structure.setAllowances(request.getAllowances());
        return toResponse(salaryStructureRepository.save(structure));
    }

    @Override
    @Transactional
    public List<SalaryStructureResponse> getHistory(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));
        if (salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(employeeId).isEmpty()) {
            createInitial(employee);
        }
        return salaryStructureRepository.findByEmployeeIdOrderByEffectiveFromDesc(employeeId)
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public SalaryStructure getForPayroll(Employee employee, LocalDate payrollEndDate) {
        return salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        employee.getId(), payrollEndDate)
                .orElseGet(() -> {
                    createInitial(employee);
                    return salaryStructureRepository
                            .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                                    employee.getId(), payrollEndDate)
                            .orElseGet(() -> legacyStructure(employee));
                });
    }

    @Override
    @Transactional
    public void createInitial(Employee employee) {
        if (salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(employee.getId()).isPresent()) {
            return;
        }
        LocalDate effectiveFrom = employee.getDateOfJoining() != null
                ? employee.getDateOfJoining() : LocalDate.of(1900, 1, 1);
        salaryStructureRepository.save(legacyStructure(employee, effectiveFrom));
    }

    @Override
    @Transactional
    public void updateFromEmployee(Employee employee) {
        LocalDate effectiveFrom = LocalDate.now();
        SalaryStructure latest = salaryStructureRepository
                .findFirstByEmployeeIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        employee.getId(), effectiveFrom)
                .orElse(null);
        if (latest == null) {
            createInitial(employee);
            return;
        }
        BigDecimal basic = nvl(employee.getBasicSalary());
        BigDecimal hra = nvl(employee.getHra());
        BigDecimal allowances = nvl(employee.getAllowances());
        if (latest.getBasicSalary().compareTo(basic) == 0
                && latest.getHra().compareTo(hra) == 0
                && latest.getAllowances().compareTo(allowances) == 0) {
            return;
        }

        SalaryStructure currentDate = salaryStructureRepository
                .findByEmployeeIdAndEffectiveFrom(employee.getId(), effectiveFrom)
                .orElseGet(() -> SalaryStructure.builder()
                        .employee(employee)
                        .effectiveFrom(effectiveFrom)
                        .build());
        currentDate.setBasicSalary(basic);
        currentDate.setHra(hra);
        currentDate.setAllowances(allowances);
        salaryStructureRepository.save(currentDate);
    }

    private SalaryStructure legacyStructure(Employee employee) {
        return legacyStructure(employee, employee.getDateOfJoining() != null
                ? employee.getDateOfJoining() : LocalDate.of(1900, 1, 1));
    }

    private SalaryStructure legacyStructure(Employee employee, LocalDate effectiveFrom) {
        return SalaryStructure.builder()
                .employee(employee)
                .basicSalary(nvl(employee.getBasicSalary()))
                .hra(nvl(employee.getHra()))
                .allowances(nvl(employee.getAllowances()))
                .effectiveFrom(effectiveFrom)
                .build();
    }

    private BigDecimal nvl(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private SalaryStructureResponse toResponse(SalaryStructure structure) {
        Employee employee = structure.getEmployee();
        return SalaryStructureResponse.builder()
                .id(structure.getId())
                .employeeId(employee.getId())
                .employeeName(employee.getFirstName() + " " + employee.getLastName())
                .basicSalary(structure.getBasicSalary())
                .hra(structure.getHra())
                .allowances(structure.getAllowances())
                .effectiveFrom(structure.getEffectiveFrom())
                .build();
    }
}
