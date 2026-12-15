package com.learning.ExpenseTracker.repository;

import java.math.BigDecimal;

/** Aggregate projection: total amount per calendar month. */
public interface MonthTotal {

    Number getPeriodYear();

    Number getPeriodMonth();

    BigDecimal getTotal();
}
