package com.learning.ExpenseTracker;

import com.learning.ExpenseTracker.entity.Income;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IncomeIntegrationTest extends AbstractIntegrationTest {

    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void login() throws Exception {
        aliceToken = registerAndLogin("alice");
        bobToken = registerAndLogin("bob");
    }

    private Map<String, Object> body(String title, String category, Object amount, Object date) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("category", category);
        map.put("amount", amount);
        map.put("date", date);
        return map;
    }

    private int createIncome(String token, String title, String category, String amount, LocalDate date)
            throws Exception {
        String response = mockMvc.perform(withToken(post("/incomes"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body(title, category, new BigDecimal(amount), date.toString()))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    @Test
    void createReadUpdateDeleteIncome() throws Exception {
        LocalDate today = LocalDate.now();

        String created = mockMvc.perform(withToken(post("/incomes"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("Salary", "  salary ", new BigDecimal("85000.50"), today.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("SALARY"))
                .andExpect(jsonPath("$.amount").value(85000.5))
                .andReturn().getResponse().getContentAsString();
        int id = objectMapper.readTree(created).get("id").asInt();

        mockMvc.perform(withToken(get("/incomes/" + id), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Salary"))
                .andExpect(jsonPath("$.date").value(today.toString()));

        mockMvc.perform(withToken(put("/incomes/" + id), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("Freelance gig", "freelance", new BigDecimal("12000"), today.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Freelance gig"))
                .andExpect(jsonPath("$.category").value("FREELANCE"))
                .andExpect(jsonPath("$.amount").value(12000.0));

        mockMvc.perform(withToken(delete("/incomes/" + id), aliceToken))
                .andExpect(status().isOk());

        mockMvc.perform(withToken(get("/incomes/" + id), aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void clientSuppliedIdOnCreateIsIgnored() throws Exception {
        int existing = createIncome(aliceToken, "Salary", "SALARY", "1000", LocalDate.now());

        Map<String, Object> payload = body("Takeover", "BONUS", new BigDecimal("5"), LocalDate.now().toString());
        payload.put("id", existing);

        String response = mockMvc.perform(withToken(post("/incomes"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertEquals(2, incomeRepository.count());
        assertEquals("Salary", incomeRepository.findById(existing).orElseThrow().getTitle());
        org.junit.jupiter.api.Assertions.assertNotEquals(existing, objectMapper.readTree(response).get("id").asInt());
    }

    @Test
    void rejectsInvalidIncomePayloads() throws Exception {
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();

        Object[][] cases = {
                {"", "SALARY", new BigDecimal("10"), today, "title"},
                {"Ok", "", new BigDecimal("10"), today, "category"},
                {"Ok", "SALARY", new BigDecimal("0"), today, "amount"},
                {"Ok", "SALARY", new BigDecimal("-5"), today, "amount"},
                {"Ok", "SALARY", new BigDecimal("10.123"), today, "amount"},
                {"Ok", "SALARY", null, today, "amount"},
                {"Ok", "SALARY", new BigDecimal("10"), tomorrow, "date"},
                {"Ok", "SALARY", new BigDecimal("10"), null, "date"},
                {"x".repeat(101), "SALARY", new BigDecimal("10"), today, "title"},
                {"Ok", "c".repeat(51), new BigDecimal("10"), today, "category"},
        };

        for (Object[] c : cases) {
            mockMvc.perform(withToken(post("/incomes"), aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(body((String) c[0], (String) c[1], c[2], c[3]))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$." + c[4]).exists());
        }

        mockMvc.perform(withToken(post("/incomes"), aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isBadRequest());

        assertEquals(0, incomeRepository.count());
    }

    @Test
    void paginationSortingAndParameterValidation() throws Exception {
        LocalDate today = LocalDate.now();
        createIncome(aliceToken, "A", "SALARY", "100", today.minusDays(2));
        createIncome(aliceToken, "B", "BONUS", "300", today.minusDays(1));
        createIncome(aliceToken, "C", "OTHERS", "200", today);

        // default: newest date first
        mockMvc.perform(withToken(get("/incomes"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].title").value("C"));

        mockMvc.perform(withToken(get("/incomes?sortBy=amount&direction=desc&size=2"), aliceToken))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("B"));

        for (String bad : new String[]{
                "sortBy=password", "direction=sideways", "size=0", "size=101", "page=-1",
                "month=5", "year=1999", "year=2101", "year=2026&month=13", "year=2026&month=0",
                "year=abc"}) {
            mockMvc.perform(withToken(get("/incomes?" + bad), aliceToken))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void monthAndYearFilteringUsesInclusiveStartAndExclusiveEnd() throws Exception {
        createIncome(aliceToken, "Dec 31", "SALARY", "100", LocalDate.of(2025, 12, 31));
        createIncome(aliceToken, "Jan 1", "SALARY", "200", LocalDate.of(2026, 1, 1));
        createIncome(aliceToken, "Jan 31", "SALARY", "300", LocalDate.of(2026, 1, 31));
        createIncome(aliceToken, "Feb 1", "SALARY", "400", LocalDate.of(2026, 2, 1));

        mockMvc.perform(withToken(get("/incomes?year=2026&month=1&sortBy=date&direction=asc"), aliceToken))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Jan 1"))
                .andExpect(jsonPath("$.content[1].title").value("Jan 31"));

        mockMvc.perform(withToken(get("/incomes?year=2025&month=12"), aliceToken))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Dec 31"));

        mockMvc.perform(withToken(get("/incomes?year=2026"), aliceToken))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(withToken(get("/incomes?year=2024&month=2"), aliceToken))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void incomeEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/incomes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/incomes/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/incomes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------------- cross-user isolation ----------------

    @Test
    void bobCannotReadUpdateOrDeleteAlicesIncome() throws Exception {
        int aliceIncome = createIncome(aliceToken, "Alice salary", "SALARY", "500", LocalDate.now());

        mockMvc.perform(withToken(get("/incomes/" + aliceIncome), bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(put("/incomes/" + aliceIncome), bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("Hacked", "SALARY", new BigDecimal("1"), LocalDate.now().toString()))))
                .andExpect(status().isNotFound());

        mockMvc.perform(withToken(delete("/incomes/" + aliceIncome), bobToken))
                .andExpect(status().isNotFound());

        Income unchanged = incomeRepository.findById(aliceIncome).orElseThrow();
        assertEquals("Alice salary", unchanged.getTitle());
        assertEquals(0, new BigDecimal("500").compareTo(unchanged.getAmount()));
    }

    @Test
    void incomeListIsScopedToTheAuthenticatedUser() throws Exception {
        createIncome(aliceToken, "Alice salary", "SALARY", "500", LocalDate.now());
        createIncome(bobToken, "Bob salary", "SALARY", "900", LocalDate.now());

        mockMvc.perform(withToken(get("/incomes"), bobToken))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Bob salary"));

        mockMvc.perform(withToken(get("/incomes?year=" + LocalDate.now().getYear()), bobToken))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Bob salary"));
    }
}
