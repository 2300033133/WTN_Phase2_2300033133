package com.payroll.department.controller;

import com.payroll.department.service.DepartmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DepartmentControllerPaginationTest {

    @Mock
    private DepartmentService departmentService;

    @InjectMocks
    private DepartmentController departmentController;

    @Test
    void clampsNegativePageToZeroAndPreservesAscendingSort() {
        Pageable pageable = invokeAndCapture(-2, 20);

        assertEquals(0, pageable.getPageNumber());
        assertEquals(20, pageable.getPageSize());
        assertEquals(Sort.Direction.ASC, pageable.getSort().getOrderFor("id").getDirection());
    }

    @Test
    void clampsZeroPageSizeToOne() {
        assertEquals(1, invokeAndCapture(0, 0).getPageSize());
    }

    @Test
    void clampsNegativePageSizeToOne() {
        assertEquals(1, invokeAndCapture(0, -4).getPageSize());
    }

    @Test
    void preservesNormalPageSize() {
        assertEquals(25, invokeAndCapture(3, 25).getPageSize());
    }

    @Test
    void capsPageSizeAtOneHundred() {
        assertEquals(100, invokeAndCapture(0, 101).getPageSize());
    }

    private Pageable invokeAndCapture(int page, int size) {
        departmentController.getEmployeesByDepartment(7L, page, size);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(departmentService).getEmployeesByDepartment(eq(7L), captor.capture());
        return captor.getValue();
    }
}
