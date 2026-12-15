package com.learning.ExpenseTracker.config;

import com.learning.ExpenseTracker.AbstractIntegrationTest;
import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DevDataSeederTest extends AbstractIntegrationTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    private DevDataSeeder newSeeder() {
        return new DevDataSeeder(userRepository, expenseRepository,
                incomeRepository, budgetRepository, passwordEncoder);
    }

    @Test
    void seedsIncomesAndBudgetsForLastThreeMonthsIdempotently() throws Exception {
        DevDataSeeder seeder = newSeeder();

        seeder.run();
        long incomes = incomeRepository.count();
        long budgets = budgetRepository.count();
        seeder.run(); // simulated restart

        assertEquals(incomes, incomeRepository.count());
        assertEquals(budgets, budgetRepository.count());
        assertEquals(6, budgetRepository.count());

        YearMonth current = YearMonth.now();
        LocalDate today = LocalDate.now();

        for (String username : List.of(DevDataSeeder.ALICE_USERNAME, DevDataSeeder.BOB_USERNAME)) {
            User user = userRepository.findByUsername(username).orElseThrow();

            var userBudgets = budgetRepository.findByUserOrderByBudgetYearDescBudgetMonthDesc(user);
            assertEquals(3, userBudgets.size());
            assertEquals(current.getYear(), userBudgets.get(0).getBudgetYear());
            assertEquals(current.getMonthValue(), userBudgets.get(0).getBudgetMonth());
            assertTrue(userBudgets.stream().allMatch(b -> b.getAmount().signum() > 0));

            Set<YearMonth> incomeMonths = new java.util.HashSet<>();
            incomeRepository.findAll().stream()
                    .filter(i -> i.getAmount().signum() > 0)
                    .forEach(i -> {
                        assertTrue(!i.getDate().isAfter(today));
                        incomeMonths.add(YearMonth.from(i.getDate()));
                    });
            assertEquals(Set.of(current, current.minusMonths(1), current.minusMonths(2)), incomeMonths);
        }
    }

    @Test
    void addsIncomesAndBudgetsToExistingUserWithoutTouchingExpenses() throws Exception {
        DevDataSeeder seeder = newSeeder();
        seeder.run();

        // Simulate a Phase 1 database: users and expenses exist, no incomes/budgets.
        incomeRepository.deleteAll();
        budgetRepository.deleteAll();
        long expensesBefore = expenseRepository.count();

        seeder.run();

        assertEquals(expensesBefore, expenseRepository.count());
        assertTrue(incomeRepository.count() > 0);
        assertEquals(6, budgetRepository.count());
    }

    @Test
    void seedsTwoUsersWithThirtyExpensesEachAndIsIdempotent() throws Exception {
        DevDataSeeder seeder = newSeeder();

        seeder.run();
        seeder.run(); // simulated restart

        assertEquals(2, userRepository.count());
        assertEquals(60, expenseRepository.count());

        LocalDate today = LocalDate.now();
        Set<String> allCategories = new java.util.HashSet<>();

        for (String username : List.of(DevDataSeeder.ALICE_USERNAME, DevDataSeeder.BOB_USERNAME)) {
            User user = userRepository.findByUsername(username).orElseThrow();
            assertTrue(user.getPassword().startsWith("$2"), "password must be BCrypt hashed");

            List<Expense> expenses = expenseRepository.findByUser(user);
            assertEquals(30, expenses.size());

            for (Expense e : expenses) {
                assertTrue(e.getAmount().signum() > 0);
                assertTrue(!e.getDate().isAfter(today));
                assertTrue(e.getDate().isAfter(today.minusDays(95)));
            }
            allCategories.addAll(expenses.stream().map(Expense::getCategory).collect(Collectors.toSet()));
        }

        assertEquals(
                Set.of("FOOD", "SHOPPING", "TRANSPORT", "RENT",
                        "ENTERTAINMENT", "HEALTHCARE", "UTILITIES", "OTHERS"),
                allCategories);
    }

    @Test
    void seededUsersCanLogIn() throws Exception {
        newSeeder().run();

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", DevDataSeeder.ALICE_USERNAME,
                                "password", DevDataSeeder.ALICE_PASSWORD))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", DevDataSeeder.BOB_USERNAME,
                                "password", DevDataSeeder.BOB_PASSWORD))))
                .andExpect(status().isOk());
    }
}
