package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.BudgetStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BudgetStatusTest {

    @ParameterizedTest
    @CsvSource({
            "0.00,       WITHIN_BUDGET",
            "799.99,     WITHIN_BUDGET",
            "800.00,     APPROACHING_LIMIT",
            "800.01,     APPROACHING_LIMIT",
            "999.99,     APPROACHING_LIMIT",
            "1000.00,    LIMIT_REACHED",
            "1000.01,    EXCEEDED",
            "5000.00,    EXCEEDED"
    })
    void statusBoundariesForBudgetOf1000(String expenses, BudgetStatus expected) {
        assertEquals(expected,
                DashboardService.resolveStatus(new BigDecimal(expenses), new BigDecimal("1000.00")));
    }

    @Test
    void notSetWhenNoBudget() {
        assertEquals(BudgetStatus.NOT_SET,
                DashboardService.resolveStatus(new BigDecimal("500"), null));
    }

    @Test
    void zeroOrNegativeBudgetNeverDividesByZero() {
        assertEquals(BudgetStatus.NOT_SET,
                DashboardService.resolveStatus(new BigDecimal("500"), BigDecimal.ZERO));
        assertNull(DashboardService.utilizationPercent(new BigDecimal("500"), BigDecimal.ZERO));
        assertNull(DashboardService.utilizationPercent(new BigDecimal("500"), null));
    }

    @Test
    void utilizationIsRoundedHalfUpToTwoDecimals() {
        assertEquals(new BigDecimal("33.33"),
                DashboardService.utilizationPercent(new BigDecimal("1"), new BigDecimal("3")));
        assertEquals(new BigDecimal("66.67"),
                DashboardService.utilizationPercent(new BigDecimal("2"), new BigDecimal("3")));
        assertEquals(new BigDecimal("110.00"),
                DashboardService.utilizationPercent(new BigDecimal("1100"), new BigDecimal("1000")));
    }
}
