package com.learning.ExpenseTracker.config;

import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.Income;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.IncomeRepository;
import com.learning.ExpenseTracker.repository.MonthlyBudgetRepository;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Seeds two demo users with ~30 INR expenses each over the last ~90 days, plus
 * incomes and monthly budgets for the current and previous two months.
 * LOCAL DEVELOPMENT ONLY (dev profile). Idempotent per dataset: a demo user,
 * its incomes and its budgets are each created only when missing, so restarts
 * never duplicate data and existing expenses are never touched.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DevDataSeeder.class);

    // Local-development-only demo credentials (documented in README).
    static final String ALICE_USERNAME = "demo_alice";
    static final String ALICE_PASSWORD = "DemoAlice#2026";
    static final String BOB_USERNAME = "demo_bob";
    static final String BOB_PASSWORD = "DemoBob#2026";

    /** title, category, min INR, max INR */
    private record Template(String title, String category, int min, int max) {}

    private static final List<Template> TEMPLATES = List.of(
            new Template("Grocery shopping", "FOOD", 800, 3500),
            new Template("Restaurant dinner", "FOOD", 400, 2200),
            new Template("Swiggy order", "FOOD", 250, 900),
            new Template("Coffee and snacks", "FOOD", 120, 450),
            new Template("Clothing purchase", "SHOPPING", 1200, 6500),
            new Template("Online shopping", "SHOPPING", 500, 4500),
            new Template("Metro card recharge", "TRANSPORT", 300, 1000),
            new Template("Cab ride", "TRANSPORT", 150, 700),
            new Template("Petrol", "TRANSPORT", 800, 3000),
            new Template("Movie tickets", "ENTERTAINMENT", 400, 1200),
            new Template("OTT subscription", "ENTERTAINMENT", 199, 799),
            new Template("Doctor consultation", "HEALTHCARE", 500, 1500),
            new Template("Pharmacy", "HEALTHCARE", 200, 2500),
            new Template("Electricity bill", "UTILITIES", 900, 3200),
            new Template("Internet bill", "UTILITIES", 700, 1200),
            new Template("Mobile recharge", "UTILITIES", 239, 799),
            new Template("Gift for friend", "OTHERS", 500, 3000),
            new Template("Miscellaneous", "OTHERS", 100, 1500)
    );

    /** Per-user income amounts and target budget utilization (oldest month first). */
    private record Profile(String username, String password, long randomSeed, int monthlyRent,
                           int salary, int freelanceMin, int freelanceMax,
                           double[] utilizationTargets) {}

    // Alice: comfortably within, then approaching, then exceeding the budget.
    // Bob: approaching, exceeding, then well within the budget.
    private static final List<Profile> PROFILES = List.of(
            new Profile(ALICE_USERNAME, ALICE_PASSWORD, 1L, 18000,
                    85000, 8000, 25000, new double[]{0.70, 0.92, 1.10}),
            new Profile(BOB_USERNAME, BOB_PASSWORD, 2L, 12500,
                    62000, 5000, 15000, new double[]{0.85, 1.12, 0.55})
    );

    private static final int BUDGET_ROUNDING_STEP = 500;
    private static final BigDecimal DEFAULT_BUDGET = BigDecimal.valueOf(30000);

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;
    private final MonthlyBudgetRepository budgetRepository;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(UserRepository userRepository,
                         ExpenseRepository expenseRepository,
                         IncomeRepository incomeRepository,
                         MonthlyBudgetRepository budgetRepository,
                         PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.incomeRepository = incomeRepository;
        this.budgetRepository = budgetRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        PROFILES.forEach(this::seedUser);
    }

    private void seedUser(Profile profile) {

        User user = userRepository.findByUsername(profile.username()).orElse(null);

        if (user == null) {
            user = new User();
            user.setUsername(profile.username());
            user.setPassword(passwordEncoder.encode(profile.password()));
            user.setRole("USER");
            user = userRepository.save(user);
            seedExpenses(user, profile);
        } else {
            logger.info("Demo user '{}' already exists; keeping existing expenses.",
                    profile.username());
        }

        if (incomeRepository.countByUser(user) == 0) {
            seedIncomes(user, profile);
        }
        if (budgetRepository.countByUser(user) == 0) {
            seedBudgets(user, profile);
        }
    }

    // ---------------------------------------------------------------
    // Expenses (unchanged generation logic)
    // ---------------------------------------------------------------

    private void seedExpenses(User user, Profile profile) {

        LocalDate today = LocalDate.now();
        Random random = new Random(profile.randomSeed());
        List<Expense> expenses = new ArrayList<>();

        // 3 monthly rent payments (1st of current and previous two months)
        for (int monthsAgo = 0; monthsAgo < 3; monthsAgo++) {
            LocalDate rentDate = today.minusMonths(monthsAgo).withDayOfMonth(1);
            expenses.add(expense(user, "Monthly rent", "RENT",
                    BigDecimal.valueOf(profile.monthlyRent()), rentDate));
        }

        // 27 varied expenses within the last 90 days
        for (int i = 0; i < 27; i++) {
            Template t = TEMPLATES.get((i + (int) profile.randomSeed()) % TEMPLATES.size());
            BigDecimal amount = BigDecimal.valueOf(
                    t.min() + random.nextInt(t.max() - t.min() + 1));
            LocalDate date = today.minusDays(random.nextInt(90));
            expenses.add(expense(user, t.title(), t.category(), amount, date));
        }

        expenseRepository.saveAll(expenses);

        logger.info("Seeded demo user '{}' with {} expenses (local development only).",
                profile.username(), expenses.size());
    }

    private static Expense expense(User user, String title, String category,
                                   BigDecimal amount, LocalDate date) {
        Expense expense = new Expense();
        expense.setUser(user);
        expense.setTitle(title);
        expense.setCategory(category);
        expense.setAmount(amount.setScale(2));
        expense.setDate(date);
        return expense;
    }

    // ---------------------------------------------------------------
    // Incomes: salary every month plus varied extras, last three months
    // ---------------------------------------------------------------

    private void seedIncomes(User user, Profile profile) {

        LocalDate today = LocalDate.now();
        YearMonth current = YearMonth.from(today);
        Random random = new Random(profile.randomSeed() + 100);
        List<Income> incomes = new ArrayList<>();

        for (int monthsAgo = 2; monthsAgo >= 0; monthsAgo--) {
            YearMonth ym = current.minusMonths(monthsAgo);

            incomes.add(income(user, "Monthly salary", "SALARY",
                    BigDecimal.valueOf(profile.salary()), clamp(ym, 1, today)));

            incomes.add(income(user, "Freelance project payment", "FREELANCE",
                    BigDecimal.valueOf(randomBetween(random, profile.freelanceMin(), profile.freelanceMax())),
                    clamp(ym, 12, today)));

            incomes.add(income(user, "Mutual fund dividend", "INVESTMENT",
                    BigDecimal.valueOf(randomBetween(random, 1200, 4500)),
                    clamp(ym, 20, today)));

            // A few one-off items so categories differ per month.
            if (monthsAgo == 1) {
                incomes.add(income(user, "Performance bonus", "BONUS",
                        BigDecimal.valueOf(randomBetween(random, 10000, 20000)), clamp(ym, 25, today)));
            }
            if (monthsAgo == 2 || monthsAgo == 0) {
                incomes.add(income(user, "Side business sales", "BUSINESS",
                        BigDecimal.valueOf(randomBetween(random, 4000, 9000)), clamp(ym, 8, today)));
            }
            if (monthsAgo == 0) {
                incomes.add(income(user, "Cashback and refunds", "OTHERS",
                        BigDecimal.valueOf(randomBetween(random, 300, 1500)), clamp(ym, 5, today)));
            }
        }

        incomeRepository.saveAll(incomes);

        logger.info("Seeded {} incomes for demo user '{}' (local development only).",
                incomes.size(), profile.username());
    }

    private static int randomBetween(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    /** The given day of the month, limited to the month length and never in the future. */
    private static LocalDate clamp(YearMonth ym, int day, LocalDate today) {
        LocalDate date = ym.atDay(Math.min(day, ym.lengthOfMonth()));
        return date.isAfter(today) ? today : date;
    }

    private static Income income(User user, String title, String category,
                                 BigDecimal amount, LocalDate date) {
        Income income = new Income();
        income.setUser(user);
        income.setTitle(title);
        income.setCategory(category);
        income.setAmount(amount.setScale(2));
        income.setDate(date);
        return income;
    }

    // ---------------------------------------------------------------
    // Budgets: sized from the user's actual monthly spending so that
    // each month lands near a different utilization level
    // ---------------------------------------------------------------

    private void seedBudgets(User user, Profile profile) {

        YearMonth current = YearMonth.now();

        Map<YearMonth, BigDecimal> spending = new HashMap<>();
        for (Expense e : expenseRepository.findByUser(user)) {
            spending.merge(YearMonth.from(e.getDate()), e.getAmount(), BigDecimal::add);
        }

        List<MonthlyBudget> budgets = new ArrayList<>();

        for (int monthsAgo = 2; monthsAgo >= 0; monthsAgo--) {
            YearMonth ym = current.minusMonths(monthsAgo);
            double target = profile.utilizationTargets()[2 - monthsAgo];

            BigDecimal spent = spending.getOrDefault(ym, BigDecimal.ZERO);
            BigDecimal amount = spent.signum() == 0
                    ? DEFAULT_BUDGET
                    : roundUpToStep(spent.divide(BigDecimal.valueOf(target), 2, RoundingMode.HALF_UP));

            MonthlyBudget budget = new MonthlyBudget();
            budget.setUser(user);
            budget.setBudgetYear(ym.getYear());
            budget.setBudgetMonth(ym.getMonthValue());
            budget.setAmount(amount.setScale(2));
            budgets.add(budget);
        }

        budgetRepository.saveAll(budgets);

        logger.info("Seeded {} monthly budgets for demo user '{}' (local development only).",
                budgets.size(), profile.username());
    }

    private static BigDecimal roundUpToStep(BigDecimal value) {
        BigDecimal step = BigDecimal.valueOf(BUDGET_ROUNDING_STEP);
        return value.divide(step, 0, RoundingMode.CEILING).multiply(step);
    }
}
