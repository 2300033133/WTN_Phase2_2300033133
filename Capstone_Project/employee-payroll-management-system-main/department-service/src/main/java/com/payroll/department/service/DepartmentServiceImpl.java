package com.payroll.department.service;

import com.payroll.department.dto.DepartmentRequest;
import com.payroll.department.dto.DepartmentResponse;
import com.payroll.department.dto.EmployeeResponse;
import com.payroll.department.dto.PageResponse;
import com.payroll.department.entity.DepartmentRecord;
import com.payroll.department.mapper.DepartmentMapper;
import com.payroll.department.mapper.EmployeeMapper;
import com.payroll.department.repository.DepartmentRepository;
import com.payroll.department.repository.EmployeeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentMapper departmentMapper;
    private final EmployeeMapper employeeMapper;

    public DepartmentServiceImpl(
            DepartmentRepository departmentRepository,
            EmployeeRepository employeeRepository,
            DepartmentMapper departmentMapper,
            EmployeeMapper employeeMapper) {
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
        this.departmentMapper = departmentMapper;
        this.employeeMapper = employeeMapper;
    }

    @Override
    @Transactional
    public DepartmentResponse addDepartment(DepartmentRequest request) {
        if (departmentRepository.existsByName(request.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department already exists with name: " + request.name());
        }

        DepartmentRecord department = new DepartmentRecord();
        department.setName(request.name());
        department.setDescription(request.description());
        DepartmentRecord saved = departmentRepository.save(department);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public DepartmentResponse updateDepartment(Long id, DepartmentRequest request) {
        DepartmentRecord department = findDepartment(id);
        departmentRepository.findByName(request.name()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Department already exists with name: " + request.name());
            }
        });

        department.setName(request.name());
        department.setDescription(request.description());
        return toResponse(departmentRepository.save(department));
    }

    @Override
    @Transactional
    public void deleteDepartment(Long id) {
        DepartmentRecord department = findDepartment(id);
        if (employeeRepository.countByDepartment_Id(id) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot delete department that still has employees assigned. Reassign employees first.");
        }
        try {
            departmentRepository.delete(department);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Department is referenced by existing records and cannot be deleted",
                    exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentResponse getDepartmentById(Long id) {
        return toResponse(findDepartment(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentResponse> getAllDepartments() {
        return departmentRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> getEmployeesByDepartment(Long departmentId, Pageable pageable) {
        if (!departmentRepository.existsById(departmentId)) {
            throw notFound(departmentId);
        }
        Page<EmployeeResponse> page = employeeRepository
                .findByDepartment_Id(departmentId, pageable)
                .map(employeeMapper::toResponse);
        return PageResponse.from(page);
    }

    private DepartmentResponse toResponse(DepartmentRecord department) {
        long employeeCount = employeeRepository.countByDepartment_Id(department.getId());
        return departmentMapper.toResponse(department, employeeCount);
    }

    private DepartmentRecord findDepartment(Long id) {
        return departmentRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found with id: " + id);
    }
}
