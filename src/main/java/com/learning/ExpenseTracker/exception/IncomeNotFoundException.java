package com.learning.ExpenseTracker.exception;

public class IncomeNotFoundException extends ResourceNotFoundException {

    public IncomeNotFoundException(String message) {
        super(message);
    }
}
