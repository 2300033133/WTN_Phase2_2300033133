package com.payroll.dto;

import com.payroll.dto.request.PayrollGenerateRequest;
import com.payroll.entity.Payroll;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PayrollValidationTest {

    private ValidatorFactory validatorFactory;
    private Validator validator;

    @BeforeEach
    void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterEach
    void tearDown() {
        validatorFactory.close();
    }

    @Test
    void validPayrollGenerateRequestPassesValidation() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .month(6)
                .year(2026)
                .build();

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void monthZeroFailsValidation() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .month(0)
                .year(2026)
                .build();

        assertViolationsOn(request, "month");
    }

    @Test
    void monthThirteenFailsValidation() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .month(13)
                .year(2026)
                .build();

        assertViolationsOn(request, "month");
    }

    @Test
    void yearBefore2000FailsValidation() {
        PayrollGenerateRequest request = PayrollGenerateRequest.builder()
                .month(6)
                .year(1999)
                .build();

        assertViolationsOn(request, "year");
    }

    @Test
    void missingMonthOrYearFailsValidation() {
        PayrollGenerateRequest missingMonth = PayrollGenerateRequest.builder()
                .year(2026)
                .build();
        PayrollGenerateRequest missingYear = PayrollGenerateRequest.builder()
                .month(6)
                .build();

        assertViolationsOn(missingMonth, "month");
        assertViolationsOn(missingYear, "year");
    }

    @Test
    void negativeBasicSalaryFailsValidation() {
        Payroll payroll = validPayroll();
        payroll.setBasicSalary(new BigDecimal("-0.01"));

        assertViolationsOn(payroll, "basicSalary");
    }

    @Test
    void negativePayrollAmountsFailValidation() {
        Payroll payroll = validPayroll();
        payroll.setHra(new BigDecimal("-0.01"));
        payroll.setAllowances(new BigDecimal("-0.01"));
        payroll.setGrossSalary(new BigDecimal("-0.01"));
        payroll.setTaxDeduction(new BigDecimal("-0.01"));
        payroll.setOtherDeductions(new BigDecimal("-0.01"));
        payroll.setNetSalary(new BigDecimal("-0.01"));

        assertViolationsOn(payroll, "hra", "allowances", "grossSalary",
                "taxDeduction", "otherDeductions", "netSalary");
    }

    @Test
    void negativeWorkingDaysOrPaidDaysFailValidation() {
        Payroll payroll = validPayroll();
        payroll.setWorkingDays(-1);
        payroll.setPaidDays(-1);

        assertViolationsOn(payroll, "workingDays", "paidDays");
    }

    @Test
    void invalidPayrollMonthAndYearFailValidation() {
        Payroll monthTooLow = validPayroll();
        monthTooLow.setPayMonth(0);
        Payroll monthTooHigh = validPayroll();
        monthTooHigh.setPayMonth(13);
        Payroll yearTooLow = validPayroll();
        yearTooLow.setPayYear(1999);

        assertViolationsOn(monthTooLow, "payMonth");
        assertViolationsOn(monthTooHigh, "payMonth");
        assertViolationsOn(yearTooLow, "payYear");
    }

    private Payroll validPayroll() {
        return Payroll.builder()
                .payMonth(6)
                .payYear(2026)
                .basicSalary(new BigDecimal("30000.00"))
                .hra(new BigDecimal("5000.00"))
                .allowances(new BigDecimal("1000.00"))
                .grossSalary(new BigDecimal("36000.00"))
                .taxDeduction(new BigDecimal("550.00"))
                .otherDeductions(BigDecimal.ZERO)
                .netSalary(new BigDecimal("35450.00"))
                .workingDays(30)
                .paidDays(30)
                .build();
    }

    private void assertViolationsOn(Object value, String... expectedProperties) {
        Set<String> actualProperties = validator.validate(value).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertTrue(actualProperties.containsAll(Set.of(expectedProperties)),
                () -> "Expected violations on " + Set.of(expectedProperties)
                        + " but got " + actualProperties);
    }
}
