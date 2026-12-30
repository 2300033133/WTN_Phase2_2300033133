package com.payroll.employee.controller;

import com.payroll.employee.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmployeeControllerPaginationTest {

    @Mock
    private EmployeeService employeeService;

    @InjectMocks
    private EmployeeController employeeController;

    @Test
    void clampsNegativePageToZero() {
        Pageable pageable = invokeAndCapture(-2, 20, "id", "ASC");

        assertEquals(0, pageable.getPageNumber());
        assertEquals(20, pageable.getPageSize());
    }

    @Test
    void clampsZeroPageSizeToOne() {
        assertEquals(1, invokeAndCapture(0, 0, "id", "ASC").getPageSize());
    }

    @Test
    void clampsNegativePageSizeToOne() {
        assertEquals(1, invokeAndCapture(0, -4, "id", "ASC").getPageSize());
    }

    @Test
    void preservesNormalPageSizeAndAscendingSort() {
        Pageable pageable = invokeAndCapture(3, 25, "name", "aSc");

        assertEquals(25, pageable.getPageSize());
        assertEquals(Sort.Direction.ASC, pageable.getSort().getOrderFor("name").getDirection());
    }

    @Test
    void capsPageSizeAtOneHundred() {
        assertEquals(100, invokeAndCapture(0, 101, "id", "ASC").getPageSize());
    }

    @Test
    void preservesDescendingSortSelection() {
        Pageable pageable = invokeAndCapture(0, 10, "createdAt", "dEsC");

        assertEquals(Sort.Direction.DESC,
                pageable.getSort().getOrderFor("createdAt").getDirection());
    }

    private Pageable invokeAndCapture(int page, int size, String sortBy, String direction) {
        employeeController.getAllEmployees(page, size, sortBy, direction);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(employeeService).getAllEmployees(captor.capture());
        return captor.getValue();
    }
}
