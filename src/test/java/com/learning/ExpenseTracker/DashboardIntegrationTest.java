package com.learning.ExpenseTracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.learning.ExpenseTracker.dto.MonthlyHistoryDTO;
import com.learning.ExpenseTracker.service.DashboardService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private DashboardService dashboardService;

    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void login() throws Exception {
        aliceToken = registerAndLogin("alice");
        bobToken = registerAndLogin("bob");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private JsonNode summary(String token, int year, int month) throws Exception {
        String content = mockMvc.perform(withToken(
                        get("/dashboard/summary?year=" + year + "&month=" + month), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(content);
    }

    private static void assertDecimal(String expected, JsonNode actual) {
        assertTrue(!actual.isNull(), "expected " + expected + " but was null");
        assertEquals(0, new BigDecimal(expected).compareTo(actual.decimalValue()),
                "expected " + expected + " but was " + actual);
    }

    // ---------------- summary ----------------

    @Test
    void summaryCalculationsAreCorrect() throws Exception {
        saveIncome("alice", "salary", "85000.00", LocalDate.of(2026, 12, 1));
        saveIncome("alice", "FREELANCE", "10000.50", LocalDate.of(2026, 12, 10));
        saveIncome("alice", "Salary", "100.00", LocalDate.of(2026, 12, 15));
        saveExpense("alice", "FOOD", "1500.25", LocalDate.of(2026, 12, 3));
        saveExpense("alice", "food", "500.00", LocalDate.of(2026, 12, 4));
        saveExpense("alice", "RENT", "18000.00", LocalDate.of(2026, 12, 1));
        saveBudget("alice", 2026, 12, "40000.00");

        JsonNode s = summary(aliceToken, 2026, 12);

        assertEquals(2026, s.get("year").asInt());
        assertEquals(12, s.get("month").asInt());
        assertDecimal("95100.50", s.get("totalIncome"));
        assertDecimal("20000.25", s.get("totalExpenses"));
        assertDecimal("75100.25", s.get("remainingBalance"));
        assertDecimal("40000.00", s.get("monthlyBudget"));
        assertDecimal("19999.75", s.get("remainingBudget"));
        assertDecimal("50.00", s.get("budgetUtilizationPercent")); // 20000.25 / 40000 = 50.0006 -> 50.00
        assertEquals("WITHIN_BUDGET", s.get("budgetStatus").asText());
        assertEquals(3, s.get("expenseCount").asInt());
        assertEquals(3, s.get("incomeCount").asInt());

        JsonNode expenseCats = s.get("expenseByCategory");
        assertEquals(2, expenseCats.size());
        assertDecimal("18000.00", expenseCats.get("RENT"));
        assertDecimal("2000.25", expenseCats.get("FOOD"));
        assertEquals("RENT", expenseCats.fieldNames().next(), "largest category first");

        JsonNode incomeCats = s.get("incomeByCategory");
        assertDecimal("85100.00", incomeCats.get("SALARY"));
        assertDecimal("10000.50", incomeCats.get("FREELANCE"));
    }

    @Test
    void monthWithNoTransactionsAndNoBudgetIsHandledGracefully() throws Exception {
        JsonNode s = summary(aliceToken, 2026, 3);

        assertDecimal("0.00", s.get("totalIncome"));
        assertDecimal("0.00", s.get("totalExpenses"));
        assertDecimal("0.00", s.get("remainingBalance"));
        assertTrue(s.get("monthlyBudget").isNull());
        assertTrue(s.get("remainingBudget").isNull());
        assertTrue(s.get("budgetUtilizationPercent").isNull());
        assertEquals("NOT_SET", s.get("budgetStatus").asText());
        assertEquals(0, s.get("expenseCount").asInt());
        assertEquals(0, s.get("incomeCount").asInt());
        assertEquals(0, s.get("expenseByCategory").size());
        assertEquals(0, s.get("incomeByCategory").size());
    }

    @Test
    void budgetWithoutTransactionsIsWithinBudgetAtZeroPercent() throws Exception {
        saveBudget("alice", 2026, 5, "10000");

        JsonNode s = summary(aliceToken, 2026, 5);

        assertDecimal("10000.00", s.get("monthlyBudget"));
        assertDecimal("10000.00", s.get("remainingBudget"));
        assertDecimal("0.00", s.get("budgetUtilizationPercent"));
        assertEquals("WITHIN_BUDGET", s.get("budgetStatus").asText());
    }

    @Test
    void expensesWithoutBudgetOrIncomeGiveNegativeBalanceAndNotSetStatus() throws Exception {
        saveExpense("alice", "FOOD", "300.00", LocalDate.of(2026, 4, 10));

        JsonNode s = summary(aliceToken, 2026, 4);

        assertDecimal("-300.00", s.get("remainingBalance"));
        assertEquals("NOT_SET", s.get("budgetStatus").asText());
        assertTrue(s.get("monthlyBudget").isNull());
    }

    @Test
    void budgetStatusIsDeterminedEndToEnd() throws Exception {
        saveBudget("alice", 2026, 6, "1000");

        String[][] cases = {
                {"799.99", "WITHIN_BUDGET", "79.999"},
                {"800.00", "APPROACHING_LIMIT", "80.00"},
                {"1000.00", "LIMIT_REACHED", "100.00"},
                {"1000.01", "EXCEEDED", "100.00"},
        };

        for (String[] c : cases) {
            expenseRepository.deleteAll();
            saveExpense("alice", "FOOD", c[0], LocalDate.of(2026, 6, 15));

            JsonNode s = summary(aliceToken, 2026, 6);
            assertEquals(c[1], s.get("budgetStatus").asText(), "expenses " + c[0]);
        }

        // Exceeded: negative remaining budget and utilization above 100.
        JsonNode exceeded = summary(aliceToken, 2026, 6);
        assertDecimal("-0.01", exceeded.get("remainingBudget"));
        assertDecimal("100.00", exceeded.get("budgetUtilizationPercent"));
    }

    @Test
    void monthBoundariesAreInclusiveStartAndExclusiveEnd() throws Exception {
        saveExpense("alice", "FOOD", "1.00", LocalDate.of(2026, 2, 28));  // previous month
        saveExpense("alice", "FOOD", "10.00", LocalDate.of(2026, 3, 1));   // first day: included
        saveExpense("alice", "FOOD", "100.00", LocalDate.of(2026, 3, 31)); // last day: included
        saveExpense("alice", "FOOD", "1000.00", LocalDate.of(2026, 4, 1)); // next month

        saveIncome("alice", "SALARY", "5.00", LocalDate.of(2026, 2, 28));
        saveIncome("alice", "SALARY", "50.00", LocalDate.of(2026, 3, 1));
        saveIncome("alice", "SALARY", "500.00", LocalDate.of(2026, 3, 31));
        saveIncome("alice", "SALARY", "5000.00", LocalDate.of(2026, 4, 1));

        JsonNode s = summary(aliceToken, 2026, 3);

        assertDecimal("110.00", s.get("totalExpenses"));
        assertEquals(2, s.get("expenseCount").asInt());
        assertDecimal("550.00", s.get("totalIncome"));
        assertEquals(2, s.get("incomeCount").asInt());
    }

    @Test
    void yearBoundaryDecemberAndJanuaryAreSeparated() throws Exception {
        saveExpense("alice", "FOOD", "100.00", LocalDate.of(2025, 12, 31));
        saveExpense("alice", "FOOD", "200.00", LocalDate.of(2026, 1, 1));
        saveIncome("alice", "SALARY", "1000.00", LocalDate.of(2025, 12, 31));
        saveIncome("alice", "SALARY", "2000.00", LocalDate.of(2026, 1, 1));

        JsonNode december = summary(aliceToken, 2025, 12);
        assertDecimal("100.00", december.get("totalExpenses"));
        assertDecimal("1000.00", december.get("totalIncome"));

        JsonNode january = summary(aliceToken, 2026, 1);
        assertDecimal("200.00", january.get("totalExpenses"));
        assertDecimal("2000.00", january.get("totalIncome"));
    }

    @Test
    void summaryDefaultsToCurrentMonth() throws Exception {
        LocalDate today = LocalDate.now();
        saveExpense("alice", "FOOD", "42.00", today);

        mockMvc.perform(withToken(get("/dashboard/summary"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(today.getYear()))
                .andExpect(jsonPath("$.month").value(today.getMonthValue()))
                .andExpect(jsonPath("$.totalExpenses").value(42.0));
    }

    @Test
    void summaryValidatesYearAndMonth() throws Exception {
        for (String query : new String[]{"month=13", "month=0", "year=1999", "year=2101", "year=x"}) {
            mockMvc.perform(withToken(get("/dashboard/summary?" + query), aliceToken))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void summaryIsIsolatedBetweenUsers() throws Exception {
        saveIncome("alice", "SALARY", "85000.00", LocalDate.of(2026, 12, 1));
        saveExpense("alice", "FOOD", "9999.00", LocalDate.of(2026, 12, 2));
        saveBudget("alice", 2026, 12, "20000");

        saveIncome("bob", "SALARY", "1000.00", LocalDate.of(2026, 12, 1));
        saveExpense("bob", "RENT", "250.00", LocalDate.of(2026, 12, 2));

        JsonNode bob = summary(bobToken, 2026, 12);

        assertDecimal("1000.00", bob.get("totalIncome"));
        assertDecimal("250.00", bob.get("totalExpenses"));
        assertDecimal("750.00", bob.get("remainingBalance"));
        assertEquals(1, bob.get("expenseCount").asInt());
        assertEquals(1, bob.get("incomeCount").asInt());
        assertEquals("NOT_SET", bob.get("budgetStatus").asText());
        assertTrue(bob.get("monthlyBudget").isNull());
        assertTrue(bob.get("expenseByCategory").has("RENT"));
        assertTrue(!bob.get("expenseByCategory").has("FOOD"));
    }

    @Test
    void dashboardRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/dashboard/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/dashboard/history")).andExpect(status().isUnauthorized());
    }

    // ---------------- history ----------------

    @Test
    void historyDefaultsToSixMonthsOldestFirstWithEmptyMonthsIncluded() throws Exception {
        YearMonth current = YearMonth.now();
        saveIncome("alice", "SALARY", "1000.00", current.atDay(1));
        saveExpense("alice", "FOOD", "400.00", current.atDay(1));
        saveIncome("alice", "SALARY", "2000.00", current.minusMonths(2).atDay(1));
        saveExpense("alice", "FOOD", "2500.00", current.minusMonths(2).atDay(2));
        saveExpense("alice", "FOOD", "999.00", current.minusMonths(6).atDay(15)); // outside the window

        String content = mockMvc.perform(withToken(get("/dashboard/history"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andReturn().getResponse().getContentAsString();

        JsonNode history = objectMapper.readTree(content);

        for (int i = 0; i < 6; i++) {
            YearMonth expected = current.minusMonths(5 - i);
            assertEquals(expected.getYear(), history.get(i).get("year").asInt());
            assertEquals(expected.getMonthValue(), history.get(i).get("month").asInt());
            assertEquals(expected.toString(), history.get(i).get("period").asText());
        }

        // current month
        assertDecimal("1000.00", history.get(5).get("income"));
        assertDecimal("400.00", history.get(5).get("expenses"));
        assertDecimal("600.00", history.get(5).get("remainingBalance"));
        // two months ago
        assertDecimal("2000.00", history.get(3).get("income"));
        assertDecimal("2500.00", history.get(3).get("expenses"));
        assertDecimal("-500.00", history.get(3).get("remainingBalance"));
        // empty months
        for (int i : new int[]{0, 1, 2, 4}) {
            assertDecimal("0.00", history.get(i).get("income"));
            assertDecimal("0.00", history.get(i).get("expenses"));
            assertDecimal("0.00", history.get(i).get("remainingBalance"));
        }
    }

    @Test
    void historyHonoursRequestedMonthsAndValidatesRange() throws Exception {
        mockMvc.perform(withToken(get("/dashboard/history?months=1"), aliceToken))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(withToken(get("/dashboard/history?months=12"), aliceToken))
                .andExpect(jsonPath("$.length()").value(12));

        for (String bad : new String[]{"months=0", "months=13", "months=-1", "months=abc"}) {
            mockMvc.perform(withToken(get("/dashboard/history?" + bad), aliceToken))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void historyCrossesYearBoundaryAndRespectsMonthEdges() {
        saveExpense("alice", "FOOD", "10.00", LocalDate.of(2025, 9, 30));  // before window
        saveExpense("alice", "FOOD", "20.00", LocalDate.of(2025, 10, 1));  // first day of window
        saveExpense("alice", "FOOD", "30.00", LocalDate.of(2025, 12, 31));
        saveExpense("alice", "FOOD", "40.00", LocalDate.of(2026, 1, 1));
        saveExpense("alice", "FOOD", "50.00", LocalDate.of(2026, 1, 31));  // last day of window
        saveExpense("alice", "FOOD", "60.00", LocalDate.of(2026, 2, 1));   // after window
        saveIncome("alice", "SALARY", "700.00", LocalDate.of(2025, 12, 1));
        saveIncome("bob", "SALARY", "9999.00", LocalDate.of(2025, 12, 1)); // other user

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));

        List<MonthlyHistoryDTO> history = dashboardService.getHistory(4, LocalDate.of(2026, 1, 15));

        assertEquals(List.of("2025-10", "2025-11", "2025-12", "2026-01"),
                history.stream().map(MonthlyHistoryDTO::getPeriod).toList());

        assertEquals(new BigDecimal("20.00"), history.get(0).getExpenses());
        assertEquals(new BigDecimal("0.00"), history.get(1).getExpenses());
        assertEquals(new BigDecimal("30.00"), history.get(2).getExpenses());
        assertEquals(new BigDecimal("700.00"), history.get(2).getIncome());
        assertEquals(new BigDecimal("670.00"), history.get(2).getRemainingBalance());
        assertEquals(new BigDecimal("90.00"), history.get(3).getExpenses());
        assertEquals(new BigDecimal("-90.00"), history.get(3).getRemainingBalance());
        assertEquals(2025, history.get(2).getYear());
        assertEquals(2026, history.get(3).getYear());
    }

    @Test
    void historyIsIsolatedBetweenUsers() throws Exception {
        LocalDate today = LocalDate.now();
        saveIncome("alice", "SALARY", "5000.00", today);
        saveExpense("alice", "FOOD", "3000.00", today);

        String content = mockMvc.perform(withToken(get("/dashboard/history?months=2"), bobToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        for (JsonNode month : objectMapper.readTree(content)) {
            assertDecimal("0.00", month.get("income"));
            assertDecimal("0.00", month.get("expenses"));
        }
    }
}
