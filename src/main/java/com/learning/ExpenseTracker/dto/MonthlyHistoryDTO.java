package com.learning.ExpenseTracker.dto;

import java.math.BigDecimal;

public class MonthlyHistoryDTO {

    private final int year;
    private final int month;
    private final String period;
    private final BigDecimal income;
    private final BigDecimal expenses;
    private final BigDecimal remainingBalance;

    public MonthlyHistoryDTO(int year, int month, String period,
                             BigDecimal income, BigDecimal expenses,
                             BigDecimal remainingBalance) {
        this.year = year;
        this.month = month;
        this.period = period;
        this.income = income;
        this.expenses = expenses;
        this.remainingBalance = remainingBalance;
    }

    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    /** Chart-friendly label, e.g. "2026-12". */
    public String getPeriod() {
        return period;
    }

    public BigDecimal getIncome() {
        return income;
    }

    public BigDecimal getExpenses() {
        return expenses;
    }

    public BigDecimal getRemainingBalance() {
        return remainingBalance;
    }
}
