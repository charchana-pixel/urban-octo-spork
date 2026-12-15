package com.learning.ExpenseTracker;

import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Alice owns "Lunch" (FOOD, 500) and "Alice Only" (OTHERS, 1500).
 * Bob owns "Lunch" (FOOD, 900). Every query made as Bob must only see Bob's data.
 */
class CrossUserIsolationIntegrationTest extends AbstractIntegrationTest {

    private String aliceToken;
    private String bobToken;
    private int aliceLunchId;

    @BeforeEach
    void seedTwoUsers() throws Exception {
        aliceToken = registerAndLogin("alice");
        bobToken = registerAndLogin("bob");

        LocalDate today = LocalDate.now();
        addExpense(aliceToken, "Lunch", "FOOD", "500", today);
        addExpense(aliceToken, "Alice Only", "OTHERS", "1500", today.minusDays(1));
        addExpense(bobToken, "Lunch", "FOOD", "900", today);

        User alice = userRepository.findByUsername("alice").orElseThrow();
        aliceLunchId = expenseRepository.findByUser(alice).stream()
                .filter(e -> e.getTitle().equals("Lunch")).findFirst().orElseThrow().getId();
    }

    /** Bob must receive exactly one expense: his own 900 Lunch. */
    private void assertOnlyBobsExpense(String url) throws Exception {
        mockMvc.perform(withToken(get(url), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(900.0))
                .andExpect(jsonPath("$[0].title").value("Lunch"));
    }

    @Test
    void categoryEndpointsAreScoped() throws Exception {
        assertOnlyBobsExpense("/expenses/category/FOOD");
        assertOnlyBobsExpense("/expenses/categoryIgnoreCase/food");
        assertOnlyBobsExpense("/expenses/category/FOOD/amountGreaterThan/100");
    }

    @Test
    void titleEndpointsAreScoped() throws Exception {
        assertOnlyBobsExpense("/expenses/title/Lunch");
        assertOnlyBobsExpense("/expenses/titleContaining/unc");

        mockMvc.perform(withToken(get("/expenses/titleContaining/alice"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void amountEndpointsAreScoped() throws Exception {
        assertOnlyBobsExpense("/expenses/amountGreaterThan/100");
        assertOnlyBobsExpense("/expenses/amountLessThan/1000");
    }

    @Test
    void dateEndpointIsScoped() throws Exception {
        LocalDate today = LocalDate.now();
        assertOnlyBobsExpense("/expenses/dateBetween/" + today.minusDays(5) + "/" + today);
    }

    @Test
    void categoryOrTitleEndpointIsScoped() throws Exception {
        // Alice's "Alice Only" matches category OTHERS; Bob must still only get his own Lunch.
        assertOnlyBobsExpense("/expenses/category/OTHERS/title/Lunch");
    }

    @Test
    void sortEndpointsAreScoped() throws Exception {
        assertOnlyBobsExpense("/expenses/sort/amountDesc");
        assertOnlyBobsExpense("/expenses/sort/dateAsc");
    }

    @Test
    void listAndSummaryAreScoped() throws Exception {
        mockMvc.perform(withToken(get("/expenses"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].amount").value(900.0));

        mockMvc.perform(withToken(get("/expenses/summary"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionCount").value(1))
                .andExpect(jsonPath("$.totalSpending").value(900.0));

        mockMvc.perform(withToken(get("/expenses/summary"), aliceToken))
                .andExpect(jsonPath("$.transactionCount").value(2))
                .andExpect(jsonPath("$.totalSpending").value(2000.0));
    }

    @Test
    void bobCannotReadUpdateOrDeleteAlicesExpense() throws Exception {
        mockMvc.perform(withToken(get("/expenses/" + aliceLunchId), bobToken))
                .andExpect(status().isNotFound());

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("id", aliceLunchId);
        update.put("title", "Hacked");
        update.put("category", "FOOD");
        update.put("amount", new BigDecimal("1"));
        update.put("date", LocalDate.now().toString());

        mockMvc.perform(withToken(put("/expenses"), bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(update)))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(delete("/expenses/" + aliceLunchId), bobToken))
                .andExpect(status().isNotFound());

        Expense unchanged = expenseRepository.findById(aliceLunchId).orElseThrow();
        assertEquals("Lunch", unchanged.getTitle());
        assertEquals(0, new BigDecimal("500").compareTo(unchanged.getAmount()));
    }

    @Test
    void bobCannotOverwriteAlicesExpenseByPostingItsId() throws Exception {
        Map<String, Object> create = new LinkedHashMap<>();
        create.put("id", aliceLunchId);
        create.put("title", "Takeover");
        create.put("category", "FOOD");
        create.put("amount", new BigDecimal("1"));
        create.put("date", LocalDate.now().toString());

        mockMvc.perform(withToken(post("/expenses"), bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(create)))
                .andExpect(status().isCreated());

        Expense alicesExpense = expenseRepository.findById(aliceLunchId).orElseThrow();
        assertEquals("Lunch", alicesExpense.getTitle());

        User alice = userRepository.findByUsername("alice").orElseThrow();
        User bob = userRepository.findByUsername("bob").orElseThrow();
        List<Expense> bobs = expenseRepository.findByUser(bob);
        assertEquals(2, bobs.size());
        assertEquals(2, expenseRepository.findByUser(alice).size());
    }
}
