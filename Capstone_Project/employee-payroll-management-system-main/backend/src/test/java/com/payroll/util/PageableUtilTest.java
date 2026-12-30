package com.payroll.util;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageableUtilTest {

    @Test
    void clampsNegativePageToZero() {
        Pageable pageable = PageableUtil.build(-3, 20, "id", "ASC");

        assertEquals(0, pageable.getPageNumber());
    }

    @Test
    void clampsZeroPageSizeToOne() {
        Pageable pageable = PageableUtil.build(0, 0, "id", "ASC");

        assertEquals(1, pageable.getPageSize());
    }

    @Test
    void clampsNegativePageSizeToOne() {
        Pageable pageable = PageableUtil.build(0, -5, "id", "ASC");

        assertEquals(1, pageable.getPageSize());
    }

    @Test
    void preservesNormalPageSize() {
        Pageable pageable = PageableUtil.build(0, 25, "id", "ASC");

        assertEquals(25, pageable.getPageSize());
    }

    @Test
    void capsPageSizeAtOneHundred() {
        Pageable pageable = PageableUtil.build(0, 101, "id", "ASC");

        assertEquals(100, pageable.getPageSize());
    }

    @Test
    void preservesAscendingAndDescendingSortDirections() {
        Pageable ascending = PageableUtil.build(0, 10, "name", "ASC");
        Pageable descending = PageableUtil.build(0, 10, "name", "DESC");

        assertEquals(Sort.Direction.ASC, ascending.getSort().getOrderFor("name").getDirection());
        assertEquals(Sort.Direction.DESC, descending.getSort().getOrderFor("name").getDirection());
    }
}
