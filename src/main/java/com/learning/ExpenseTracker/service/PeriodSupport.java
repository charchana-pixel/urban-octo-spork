package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.exception.InvalidRequestException;

import java.time.LocalDate;

/** Year/month validation and start-inclusive, end-exclusive date range helpers. */
final class PeriodSupport {

    static final int MIN_YEAR = 2000;
    static final int MAX_YEAR = 2100;

    /** Start inclusive, end exclusive. */
    record DateRange(LocalDate start, LocalDate endExclusive) {}

    private PeriodSupport() {
    }

    static void validateYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new InvalidRequestException(
                    "Year must be between " + MIN_YEAR + " and " + MAX_YEAR + ".");
        }
    }

    static void validateMonth(int month) {
        if (month < 1 || month > 12) {
            throw new InvalidRequestException("Month must be between 1 and 12.");
        }
    }

    static void validate(int year, int month) {
        validateYear(year);
        validateMonth(month);
    }

    static DateRange ofMonth(int year, int month) {
        validate(year, month);
        LocalDate start = LocalDate.of(year, month, 1);
        return new DateRange(start, start.plusMonths(1));
    }

    static DateRange ofYear(int year) {
        validateYear(year);
        LocalDate start = LocalDate.of(year, 1, 1);
        return new DateRange(start, start.plusYears(1));
    }
}
