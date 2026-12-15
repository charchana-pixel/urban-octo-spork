package com.learning.ExpenseTracker.exception;

public class BudgetNotFoundException extends ResourceNotFoundException {

    public BudgetNotFoundException(String message) {
        super(message);
    }
}
