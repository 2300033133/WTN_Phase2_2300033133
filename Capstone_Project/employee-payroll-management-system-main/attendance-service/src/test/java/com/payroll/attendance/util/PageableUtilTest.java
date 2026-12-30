package com.payroll.attendance.util;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageableUtilTest {

    @Test
    void clampsNegativePageToZero() {
        Pageable pageable = PageableUtil.build(-3, 20);

        assertEquals(0, pageable.getPageNumber());
    }

    @Test
    void clampsZeroPageSizeToOne() {
        Pageable pageable = PageableUtil.build(0, 0);

        assertEquals(1, pageable.getPageSize());
    }

    @Test
    void clampsNegativePageSizeToOne() {
        Pageable pageable = PageableUtil.build(0, -5);

        assertEquals(1, pageable.getPageSize());
    }

    @Test
    void preservesNormalPageSize() {
        Pageable pageable = PageableUtil.build(0, 25);

        assertEquals(25, pageable.getPageSize());
    }

    @Test
    void capsPageSizeAtOneHundred() {
        Pageable pageable = PageableUtil.build(0, 101);

        assertEquals(100, pageable.getPageSize());
    }

    @Test
    void preservesDescendingAttendanceDateSort() {
        Pageable pageable = PageableUtil.build(0, 10);

        assertEquals(Sort.Direction.DESC,
                pageable.getSort().getOrderFor("attendanceDate").getDirection());
    }
}
