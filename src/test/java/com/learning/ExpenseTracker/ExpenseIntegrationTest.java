package com.learning.ExpenseTracker;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExpenseIntegrationTest extends AbstractIntegrationTest {

    private String token;

    @BeforeEach
    void login() throws Exception {
        token = registerAndLogin("alice");
    }

    private Map<String, Object> body(String title, String category, Object amount, Object date) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("category", category);
        map.put("amount", amount);
        map.put("date", date);
        return map;
    }

    private int firstExpenseId() throws Exception {
        String content = mockMvc.perform(withToken(get("/expenses"), token))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(content).get("content").get(0).get("id").asInt();
    }

    @Test
    void createReadUpdateDeleteExpense() throws Exception {
        LocalDate today = LocalDate.now();

        mockMvc.perform(withToken(post("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("Lunch", "  food ", new BigDecimal("250.50"), today.toString()))))
                .andExpect(status().isCreated());

        int id = firstExpenseId();

        mockMvc.perform(withToken(get("/expenses/" + id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Lunch"))
                .andExpect(jsonPath("$.category").value("FOOD"))
                .andExpect(jsonPath("$.amount").value(250.5))
                .andExpect(jsonPath("$.date").value(today.toString()));

        Map<String, Object> update = body("Dinner", "transport", new BigDecimal("300"), today.toString());
        update.put("id", id);

        mockMvc.perform(withToken(put("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(update)))
                .andExpect(status().isOk());

        mockMvc.perform(withToken(get("/expenses/" + id), token))
                .andExpect(jsonPath("$.title").value("Dinner"))
                .andExpect(jsonPath("$.category").value("TRANSPORT"))
                .andExpect(jsonPath("$.amount").value(300.0));

        mockMvc.perform(withToken(delete("/expenses/" + id), token))
                .andExpect(status().isOk());

        mockMvc.perform(withToken(get("/expenses/" + id), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updatingOrDeletingMissingExpenseReturns404() throws Exception {
        Map<String, Object> update = body("X", "FOOD", new BigDecimal("10"), LocalDate.now().toString());
        update.put("id", 99999);

        mockMvc.perform(withToken(put("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(update)))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(delete("/expenses/99999"), token))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidExpensePayloads() throws Exception {
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();

        Object[][] cases = {
                {"", "FOOD", new BigDecimal("10"), today, "title"},
                {"Ok", "", new BigDecimal("10"), today, "category"},
                {"Ok", "FOOD", new BigDecimal("0"), today, "amount"},
                {"Ok", "FOOD", new BigDecimal("-5"), today, "amount"},
                {"Ok", "FOOD", new BigDecimal("10.123"), today, "amount"},
                {"Ok", "FOOD", null, today, "amount"},
                {"Ok", "FOOD", new BigDecimal("10"), tomorrow, "date"},
                {"Ok", "FOOD", new BigDecimal("10"), null, "date"},
                {"x".repeat(101), "FOOD", new BigDecimal("10"), today, "title"},
        };

        for (Object[] c : cases) {
            mockMvc.perform(withToken(post("/expenses"), token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(body((String) c[0], (String) c[1], c[2], c[3]))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$." + c[4]).exists());
        }
    }

    @Test
    void rejectsMalformedBodyAndBadDateFormat() throws Exception {
        mockMvc.perform(withToken(post("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(withToken(post("/expenses"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("Ok", "FOOD", new BigDecimal("10"), "31/12/2026"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paginationAndSortingWorkAndAreValidated() throws Exception {
        LocalDate today = LocalDate.now();
        addExpense(token, "A", "FOOD", "100", today.minusDays(2));
        addExpense(token, "B", "FOOD", "300", today.minusDays(1));
        addExpense(token, "C", "FOOD", "200", today);

        mockMvc.perform(withToken(get("/expenses?sortBy=amount&direction=desc&size=2"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("B"));

        mockMvc.perform(withToken(get("/expenses?sortBy=date&direction=asc"), token))
                .andExpect(jsonPath("$.content[0].title").value("A"));

        for (String bad : new String[]{
                "sortBy=password", "sortBy=user", "direction=sideways",
                "size=0", "size=101", "size=abc", "page=-1"}) {
            mockMvc.perform(withToken(get("/expenses?" + bad), token))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void filterParametersAreValidated() throws Exception {
        String[] badUrls = {
                "/expenses/dateBetween/2026-02-01/2026-01-01",
                "/expenses/dateBetween/not-a-date/2026-01-01",
                "/expenses/amountGreaterThan/-1",
                "/expenses/amountLessThan/-1",
                "/expenses/amountGreaterThan/abc",
                "/expenses/category/FOOD/amountGreaterThan/-10",
        };
        for (String url : badUrls) {
            mockMvc.perform(withToken(get(url), token))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void categoryFilteringIsCaseAndWhitespaceInsensitive() throws Exception {
        addExpense(token, "Lunch", "Food", "100", LocalDate.now());
        addExpense(token, "Bus", "transport", "50", LocalDate.now());

        for (String url : new String[]{
                "/expenses/category/food", "/expenses/category/FOOD",
                "/expenses/categoryIgnoreCase/fOoD"}) {
            mockMvc.perform(withToken(get(url), token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].category").value("FOOD"));
        }
    }

    @Test
    void summaryCalculationsAreCorrect() throws Exception {
        LocalDate today = LocalDate.now();

        addExpense(token, "Lunch", "FOOD", "100.00", today);
        addExpense(token, "Snack", "food", "200.50", today);
        addExpense(token, "Rent", "RENT", "50.00", today.withDayOfMonth(1));
        addExpense(token, "Old", "SHOPPING", "1000.00", today.minusYears(1));

        String content = mockMvc.perform(withToken(get("/expenses/summary"), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode summary = objectMapper.readTree(content);

        assertDecimal("1350.50", summary.get("totalSpending"));
        assertDecimal("350.50", summary.get("thisMonth"));
        assertEquals(4, summary.get("transactionCount").asInt());

        JsonNode categories = summary.get("categoryBreakdown");
        assertDecimal("300.50", categories.get("FOOD"));
        assertDecimal("50.00", categories.get("RENT"));
        assertDecimal("1000.00", categories.get("SHOPPING"));
        assertEquals(3, categories.size());

        JsonNode monthly = summary.get("monthlySpending");
        assertEquals(12, monthly.size());
        String currentMonth = today.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        assertDecimal("350.50", monthly.get(currentMonth));
        BigDecimal monthlyTotal = BigDecimal.ZERO;
        for (JsonNode value : monthly) {
            monthlyTotal = monthlyTotal.add(value.decimalValue());
        }
        assertEquals(0, new BigDecimal("350.50").compareTo(monthlyTotal));
    }

    @Test
    void summaryForUserWithoutExpensesIsEmpty() throws Exception {
        mockMvc.perform(withToken(get("/expenses/summary"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionCount").value(0))
                .andExpect(jsonPath("$.totalSpending").value(0));
    }

    private static void assertDecimal(String expected, JsonNode actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual.decimalValue()),
                "expected " + expected + " but was " + actual);
    }
}
