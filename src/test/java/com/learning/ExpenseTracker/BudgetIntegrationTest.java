package com.learning.ExpenseTracker;

import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BudgetIntegrationTest extends AbstractIntegrationTest {

    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void login() throws Exception {
        aliceToken = registerAndLogin("alice");
        bobToken = registerAndLogin("bob");
    }

    private String amountBody(Object amount) throws Exception {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("amount", amount);
        return json(map);
    }

    @Test
    void createsThenUpdatesBudgetWithoutDuplicating() throws Exception {
        mockMvc.perform(withToken(put("/budgets/2026/12"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(amountBody(new BigDecimal("40000"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.month").value(12))
                .andExpect(jsonPath("$.amount").value(40000.0));

        int firstId = budgetRepository.findAll().get(0).getId();

        mockMvc.perform(withToken(put("/budgets/2026/12"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(amountBody(new BigDecimal("45000.50"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstId))
                .andExpect(jsonPath("$.amount").value(45000.5));

        assertEquals(1, budgetRepository.count());

        mockMvc.perform(withToken(get("/budgets/2026/12"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(45000.5));
    }

    @Test
    void listsBudgetsNewestFirstAndDeletes() throws Exception {
        for (String path : new String[]{"/budgets/2025/12", "/budgets/2026/1", "/budgets/2026/11"}) {
            mockMvc.perform(withToken(put(path), aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(amountBody(new BigDecimal("1000"))))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(withToken(get("/budgets"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].year").value(2026))
                .andExpect(jsonPath("$[0].month").value(11))
                .andExpect(jsonPath("$[1].month").value(1))
                .andExpect(jsonPath("$[2].year").value(2025));

        mockMvc.perform(withToken(delete("/budgets/2026/11"), aliceToken))
                .andExpect(status().isOk());

        mockMvc.perform(withToken(get("/budgets/2026/11"), aliceToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(delete("/budgets/2026/11"), aliceToken))
                .andExpect(status().isNotFound());

        assertEquals(2, budgetRepository.count());
    }

    @Test
    void missingBudgetReturns404() throws Exception {
        mockMvc.perform(withToken(get("/budgets/2026/3"), aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validatesYearMonthAndAmount() throws Exception {
        for (String path : new String[]{"/budgets/2026/0", "/budgets/2026/13", "/budgets/1999/5",
                "/budgets/2101/5", "/budgets/abc/5"}) {
            mockMvc.perform(withToken(put(path), aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(amountBody(new BigDecimal("1000"))))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(withToken(get(path), aliceToken)).andExpect(status().isBadRequest());
            mockMvc.perform(withToken(delete(path), aliceToken)).andExpect(status().isBadRequest());
        }

        for (Object amount : new Object[]{new BigDecimal("0"), new BigDecimal("-1"),
                new BigDecimal("10.123"), null}) {
            mockMvc.perform(withToken(put("/budgets/2026/5"), aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(amountBody(amount)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.amount").exists());
        }

        mockMvc.perform(withToken(put("/budgets/2026/5"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad"))
                .andExpect(status().isBadRequest());

        assertEquals(0, budgetRepository.count());
    }

    @Test
    void databaseEnforcesOneBudgetPerUserPerMonth() {
        saveBudget("alice", 2026, 12, "1000");

        User alice = userRepository.findByUsername("alice").orElseThrow();
        MonthlyBudget duplicate = new MonthlyBudget();
        duplicate.setUser(alice);
        duplicate.setBudgetYear(2026);
        duplicate.setBudgetMonth(12);
        duplicate.setAmount(new BigDecimal("2000"));

        assertThrows(DataIntegrityViolationException.class,
                () -> budgetRepository.saveAndFlush(duplicate));

        // A different user may have a budget for the same month.
        saveBudget("bob", 2026, 12, "3000");
        assertEquals(2, budgetRepository.count());
    }

    @Test
    void budgetEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/budgets")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/budgets/2026/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------------- cross-user isolation ----------------

    @Test
    void budgetsAreIsolatedBetweenUsers() throws Exception {
        saveBudget("alice", 2026, 12, "40000");

        mockMvc.perform(withToken(get("/budgets"), bobToken))
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(withToken(get("/budgets/2026/12"), bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(delete("/budgets/2026/12"), bobToken))
                .andExpect(status().isNotFound());

        // Bob's PUT creates his own budget and leaves Alice's untouched.
        mockMvc.perform(withToken(put("/budgets/2026/12"), bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(amountBody(new BigDecimal("999"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(999.0));

        assertEquals(2, budgetRepository.count());

        mockMvc.perform(withToken(get("/budgets/2026/12"), aliceToken))
                .andExpect(jsonPath("$.amount").value(40000.0));
    }
}
