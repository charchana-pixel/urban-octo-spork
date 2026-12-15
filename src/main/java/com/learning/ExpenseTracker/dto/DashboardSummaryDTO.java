package com.learning.ExpenseTracker.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Stable monthly financial summary. All fields are always present;
 * budget-related money fields are null when no budget is set.
 */
public class DashboardSummaryDTO {

    private final int year;
    private final int month;
    private final BigDecimal totalIncome;
    private final BigDecimal totalExpenses;
    private final BigDecimal remainingBalance;
    private final BigDecimal monthlyBudget;
    private final BigDecimal remainingBudget;
    private final BigDecimal budgetUtilizationPercent;
    private final BudgetStatus budgetStatus;
    private final long expenseCount;
    private final long incomeCount;
    private final Map<String, BigDecimal> expenseByCategory;
    private final Map<String, BigDecimal> incomeByCategory;

    public DashboardSummaryDTO(int year, int month,
                               BigDecimal totalIncome, BigDecimal totalExpenses,
                               BigDecimal remainingBalance,
                               BigDecimal monthlyBudget, BigDecimal remainingBudget,
                               BigDecimal budgetUtilizationPercent, BudgetStatus budgetStatus,
                               long expenseCount, long incomeCount,
                               Map<String, BigDecimal> expenseByCategory,
                               Map<String, BigDecimal> incomeByCategory) {
        this.year = year;
        this.month = month;
        this.totalIncome = totalIncome;
        this.totalExpenses = totalExpenses;
        this.remainingBalance = remainingBalance;
        this.monthlyBudget = monthlyBudget;
        this.remainingBudget = remainingBudget;
        this.budgetUtilizationPercent = budgetUtilizationPercent;
        this.budgetStatus = budgetStatus;
        this.expenseCount = expenseCount;
        this.incomeCount = incomeCount;
        this.expenseByCategory = expenseByCategory;
        this.incomeByCategory = incomeByCategory;
    }

    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    public BigDecimal getTotalIncome() {
        return totalIncome;
    }

    public BigDecimal getTotalExpenses() {
        return totalExpenses;
    }

    public BigDecimal getRemainingBalance() {
        return remainingBalance;
    }

    public BigDecimal getMonthlyBudget() {
        return monthlyBudget;
    }

    public BigDecimal getRemainingBudget() {
        return remainingBudget;
    }

    public BigDecimal getBudgetUtilizationPercent() {
        return budgetUtilizationPercent;
    }

    public BudgetStatus getBudgetStatus() {
        return budgetStatus;
    }

    public long getExpenseCount() {
        return expenseCount;
    }

    public long getIncomeCount() {
        return incomeCount;
    }

    public Map<String, BigDecimal> getExpenseByCategory() {
        return expenseByCategory;
    }

    public Map<String, BigDecimal> getIncomeByCategory() {
        return incomeByCategory;
    }
}
