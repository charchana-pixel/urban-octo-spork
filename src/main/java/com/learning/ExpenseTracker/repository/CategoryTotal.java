package com.learning.ExpenseTracker.repository;

import java.math.BigDecimal;

/** Aggregate projection: total amount and row count per category. */
public interface CategoryTotal {

    String getCategory();

    BigDecimal getTotal();

    long getEntryCount();
}
