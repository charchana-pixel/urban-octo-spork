package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.BudgetStatus;
import com.learning.ExpenseTracker.dto.DashboardSummaryDTO;
import com.learning.ExpenseTracker.dto.MonthlyHistoryDTO;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.InvalidRequestException;
import com.learning.ExpenseTracker.repository.CategoryTotal;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.IncomeRepository;
import com.learning.ExpenseTracker.repository.MonthTotal;
import com.learning.ExpenseTracker.repository.MonthlyBudgetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Financial dashboard calculations. All queries are scoped to the authenticated
 * user, use start-inclusive / end-exclusive date ranges and aggregate in the database.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    static final int MIN_HISTORY_MONTHS = 1;
    static final int MAX_HISTORY_MONTHS = 12;
    static final int DEFAULT_HISTORY_MONTHS = 6;

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal APPROACHING_THRESHOLD_PERCENT = BigDecimal.valueOf(80);

    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;
    private final MonthlyBudgetRepository budgetRepository;
    private final CurrentUserService currentUserService;

    public DashboardService(ExpenseRepository expenseRepository,
                            IncomeRepository incomeRepository,
                            MonthlyBudgetRepository budgetRepository,
                            CurrentUserService currentUserService) {
        this.expenseRepository = expenseRepository;
        this.incomeRepository = incomeRepository;
        this.budgetRepository = budgetRepository;
        this.currentUserService = currentUserService;
    }

    // ---------------------------------------------------------------
    // Monthly summary
    // ---------------------------------------------------------------

    /** Year and month default to the current month when null. */
    public DashboardSummaryDTO getSummary(Integer year, Integer month) {

        LocalDate today = LocalDate.now();
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();

        PeriodSupport.DateRange range = PeriodSupport.ofMonth(y, m);

        User user = currentUserService.getCurrentUser();

        List<CategoryTotal> expenseTotals =
                expenseRepository.sumByCategory(user, range.start(), range.endExclusive());
        List<CategoryTotal> incomeTotals =
                incomeRepository.sumByCategory(user, range.start(), range.endExclusive());

        BigDecimal totalExpenses = money(sum(expenseTotals));
        BigDecimal totalIncome = money(sum(incomeTotals));
        long expenseCount = expenseTotals.stream().mapToLong(CategoryTotal::getEntryCount).sum();
        long incomeCount = incomeTotals.stream().mapToLong(CategoryTotal::getEntryCount).sum();

        BigDecimal budgetAmount = budgetRepository
                .findByUserAndBudgetYearAndBudgetMonth(user, y, m)
                .map(MonthlyBudget::getAmount)
                .orElse(null);

        BigDecimal monthlyBudget = null;
        BigDecimal remainingBudget = null;
        BigDecimal utilization = null;

        if (budgetAmount != null) {
            monthlyBudget = money(budgetAmount);
            remainingBudget = monthlyBudget.subtract(totalExpenses);
            utilization = utilizationPercent(totalExpenses, monthlyBudget);
        }

        return new DashboardSummaryDTO(
                y, m,
                totalIncome,
                totalExpenses,
                totalIncome.subtract(totalExpenses),
                monthlyBudget,
                remainingBudget,
                utilization,
                resolveStatus(totalExpenses, monthlyBudget),
                expenseCount,
                incomeCount,
                toBreakdown(expenseTotals),
                toBreakdown(incomeTotals));
    }

    /**
     * NOT_SET without a budget; otherwise based on exact spending vs budget:
     * below 80% WITHIN_BUDGET, 80% to below 100% APPROACHING_LIMIT,
     * exactly 100% LIMIT_REACHED, above 100% EXCEEDED.
     */
    static BudgetStatus resolveStatus(BigDecimal expenses, BigDecimal budget) {

        if (budget == null || budget.signum() <= 0) {
            return BudgetStatus.NOT_SET;
        }

        // Compare expenses*100 with budget*percent to avoid rounding artifacts.
        BigDecimal scaledExpenses = expenses.multiply(HUNDRED);
        int vsBudget = scaledExpenses.compareTo(budget.multiply(HUNDRED));

        if (vsBudget > 0) {
            return BudgetStatus.EXCEEDED;
        }
        if (vsBudget == 0) {
            return BudgetStatus.LIMIT_REACHED;
        }
        if (scaledExpenses.compareTo(budget.multiply(APPROACHING_THRESHOLD_PERCENT)) >= 0) {
            return BudgetStatus.APPROACHING_LIMIT;
        }
        return BudgetStatus.WITHIN_BUDGET;
    }

    static BigDecimal utilizationPercent(BigDecimal expenses, BigDecimal budget) {
        if (budget == null || budget.signum() <= 0) {
            return null; // never divide by zero
        }
        return expenses.multiply(HUNDRED).divide(budget, SCALE, ROUNDING);
    }

    // ---------------------------------------------------------------
    // History
    // ---------------------------------------------------------------

    public List<MonthlyHistoryDTO> getHistory(Integer months) {
        return getHistory(months == null ? DEFAULT_HISTORY_MONTHS : months, LocalDate.now());
    }

    /**
     * Oldest-first list of the last {@code months} months ending with the month of
     * {@code today}, including months without transactions.
     */
    public List<MonthlyHistoryDTO> getHistory(int months, LocalDate today) {

        if (months < MIN_HISTORY_MONTHS || months > MAX_HISTORY_MONTHS) {
            throw new InvalidRequestException("Months must be between "
                    + MIN_HISTORY_MONTHS + " and " + MAX_HISTORY_MONTHS + ".");
        }

        User user = currentUserService.getCurrentUser();

        YearMonth last = YearMonth.from(today);
        YearMonth first = last.minusMonths(months - 1L);

        LocalDate start = first.atDay(1);
        LocalDate endExclusive = last.plusMonths(1).atDay(1);

        Map<YearMonth, BigDecimal> expenses =
                toMonthMap(expenseRepository.sumByMonth(user, start, endExclusive));
        Map<YearMonth, BigDecimal> incomes =
                toMonthMap(incomeRepository.sumByMonth(user, start, endExclusive));

        List<MonthlyHistoryDTO> history = new ArrayList<>(months);

        for (YearMonth ym = first; !ym.isAfter(last); ym = ym.plusMonths(1)) {
            BigDecimal income = money(incomes.getOrDefault(ym, BigDecimal.ZERO));
            BigDecimal expense = money(expenses.getOrDefault(ym, BigDecimal.ZERO));

            history.add(new MonthlyHistoryDTO(
                    ym.getYear(), ym.getMonthValue(), ym.toString(),
                    income, expense, income.subtract(expense)));
        }

        return history;
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(SCALE, ROUNDING);
    }

    private static BigDecimal sum(List<CategoryTotal> totals) {
        return totals.stream()
                .map(CategoryTotal::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Largest category first; ties broken alphabetically. */
    private static Map<String, BigDecimal> toBreakdown(List<CategoryTotal> totals) {
        Map<String, BigDecimal> breakdown = new LinkedHashMap<>();
        totals.stream()
                .sorted(Comparator.comparing(CategoryTotal::getTotal).reversed()
                        .thenComparing(CategoryTotal::getCategory))
                .forEach(t -> breakdown.put(t.getCategory(), money(t.getTotal())));
        return breakdown;
    }

    private static Map<YearMonth, BigDecimal> toMonthMap(List<MonthTotal> totals) {
        Map<YearMonth, BigDecimal> map = new LinkedHashMap<>();
        for (MonthTotal t : totals) {
            map.put(YearMonth.of(t.getPeriodYear().intValue(), t.getPeriodMonth().intValue()),
                    t.getTotal());
        }
        return map;
    }
}
