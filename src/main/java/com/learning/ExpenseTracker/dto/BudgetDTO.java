package com.learning.ExpenseTracker.dto;

import java.math.BigDecimal;

public class BudgetDTO {

    private int id;
    private int year;
    private int month;
    private BigDecimal amount;

    public BudgetDTO() {
    }

    public BudgetDTO(int id, int year, int month, BigDecimal amount) {
        this.id = id;
        this.year = year;
        this.month = month;
        this.amount = amount;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public int getMonth() {
        return month;
    }

    public void setMonth(int month) {
        this.month = month;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
