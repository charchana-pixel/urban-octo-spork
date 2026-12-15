package com.learning.ExpenseTracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.Income;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.IncomeRepository;
import com.learning.ExpenseTracker.repository.MonthlyBudgetRepository;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Base class for integration tests: "test" profile (isolated in-memory H2),
 * real security filter chain, random per-run JWT secret (no secret in the repo).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String TEST_JWT_SECRET =
            UUID.randomUUID() + "-" + UUID.randomUUID();

    protected static final String PASSWORD = "Passw0rd123";

    @DynamicPropertySource
    static void jwtSecret(DynamicPropertyRegistry registry) {
        registry.add("jwt.secret", () -> TEST_JWT_SECRET);
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected ExpenseRepository expenseRepository;

    @Autowired
    protected IncomeRepository incomeRepository;

    @Autowired
    protected MonthlyBudgetRepository budgetRepository;

    @BeforeEach
    protected void cleanDatabase() {
        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        budgetRepository.deleteAll();
        userRepository.deleteAll();
    }

    /** Inserts an expense directly (bypasses API validation so any date can be used). */
    protected void saveExpense(String username, String category, String amount, LocalDate date) {
        Expense expense = new Expense();
        expense.setUser(userRepository.findByUsername(username).orElseThrow());
        expense.setTitle("Test expense");
        expense.setCategory(category);
        expense.setAmount(new BigDecimal(amount));
        expense.setDate(date);
        expenseRepository.save(expense);
    }

    protected void saveIncome(String username, String category, String amount, LocalDate date) {
        Income income = new Income();
        income.setUser(userRepository.findByUsername(username).orElseThrow());
        income.setTitle("Test income");
        income.setCategory(category);
        income.setAmount(new BigDecimal(amount));
        income.setDate(date);
        incomeRepository.save(income);
    }

    protected void saveBudget(String username, int year, int month, String amount) {
        MonthlyBudget budget = new MonthlyBudget();
        budget.setUser(userRepository.findByUsername(username).orElseThrow());
        budget.setBudgetYear(year);
        budget.setBudgetMonth(month);
        budget.setAmount(new BigDecimal(amount));
        budgetRepository.save(budget);
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    /** Registers the user and returns a valid JWT. */
    protected String registerAndLogin(String username) throws Exception {
        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("username", username, "password", PASSWORD))));

        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", PASSWORD))))
                .andReturn().getResponse().getContentAsString();

        JsonNode node = objectMapper.readTree(body);
        return node.get("token").asText();
    }

    protected MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder,
                                                      String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    protected void addExpense(String token, String title, String category,
                              String amount, LocalDate date) throws Exception {
        mockMvc.perform(withToken(post("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "title", title,
                                "category", category,
                                "amount", new java.math.BigDecimal(amount),
                                "date", date.toString()))))
                .andReturn();
    }
}
