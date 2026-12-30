package com.payroll.department.service;

import com.payroll.department.dto.DepartmentRequest;
import com.payroll.department.dto.DepartmentResponse;
import com.payroll.department.entity.DepartmentRecord;
import com.payroll.department.mapper.DepartmentMapper;
import com.payroll.department.mapper.EmployeeMapper;
import com.payroll.department.repository.DepartmentRepository;
import com.payroll.department.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceImplTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentMapper departmentMapper;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private DepartmentServiceImpl departmentService;

    private DepartmentRecord department;

    @BeforeEach
    void setUp() {
        department = new DepartmentRecord();
        department.setId(7L);
        department.setName("Engineering");
        department.setDescription("Product engineering");
    }

    @Test
    void createsDepartmentWithZeroEmployeeCountAndRejectsDuplicateName() {
        when(departmentRepository.existsByName("Engineering")).thenReturn(false);
        when(departmentRepository.save(any(DepartmentRecord.class))).thenReturn(department);
        when(employeeRepository.countByDepartment_Id(7L)).thenReturn(0L);
        when(departmentMapper.toResponse(department, 0L))
                .thenReturn(new DepartmentResponse(7L, "Engineering", "Product engineering", 0L));

        DepartmentResponse created = departmentService.addDepartment(
                new DepartmentRequest("Engineering", "Product engineering"));

        assertEquals(7L, created.id());
        assertEquals(0L, created.employeeCount());
        when(departmentRepository.existsByName("Engineering")).thenReturn(true);
        ResponseStatusException duplicate = assertThrows(
                ResponseStatusException.class,
                () -> departmentService.addDepartment(new DepartmentRequest("Engineering", null)));
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
        verify(departmentRepository, times(1)).save(any(DepartmentRecord.class));
    }

    @Test
    void refusesToDeleteDepartmentWhileEmployeesAreAssigned() {
        when(departmentRepository.findById(7L)).thenReturn(Optional.of(department));
        when(employeeRepository.countByDepartment_Id(7L)).thenReturn(2L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> departmentService.deleteDepartment(7L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(departmentRepository, never()).delete(department);
    }

    @Test
    void departmentEmployeePageIsReadFromExistingEmployeeRows() {
        when(departmentRepository.existsById(7L)).thenReturn(true);
        when(employeeRepository.findByDepartment_Id(7L, PageRequest.of(0, 5)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 5), 0));

        assertEquals(0L, departmentService
                .getEmployeesByDepartment(7L, PageRequest.of(0, 5))
                .totalElements());
        verify(employeeRepository).findByDepartment_Id(7L, PageRequest.of(0, 5));
    }
}
