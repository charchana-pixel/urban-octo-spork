package com.learning.ExpenseTracker.dto;

public enum BudgetStatus {
    /** No budget configured for the month. */
    NOT_SET,
    /** Spending below 80% of the budget. */
    WITHIN_BUDGET,
    /** Spending from 80% up to (not including) 100% of the budget. */
    APPROACHING_LIMIT,
    /** Spending exactly equal to the budget. */
    LIMIT_REACHED,
    /** Spending above the budget. */
    EXCEEDED
}
