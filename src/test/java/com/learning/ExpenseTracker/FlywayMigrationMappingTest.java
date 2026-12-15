package com.learning.ExpenseTracker;

import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.MonthlyBudgetRepository;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the production Flyway migrations and lets Hibernate validate them against the JPA mappings
 * (ddl-auto=validate). Runs on H2 in PostgreSQL compatibility mode: this proves the migrations match the
 * entities, NOT that the SQL is accepted by a real PostgreSQL server.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flyway-${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "jwt.secret=flyway-test-only-signing-key-0123456789abcdef"
})
@ActiveProfiles("test")
class FlywayMigrationMappingTest {

    @Autowired
    private Flyway flyway;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private MonthlyBudgetRepository budgetRepository;

    @Test
    void migrationsApplyAndMatchTheEntityMappings() {
        // The context only starts if Hibernate validation of the migrated schema succeeded
        assertThat(flyway.info().applied()).hasSize(1);
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void migratedSchemaStoresMoneyAndDatesAndEnforcesConstraints() {
        User user = userRepository.save(new User(null, "flyway_user", "hash", "ROLE_USER"));

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setTitle("Rent");
        expense.setCategory("RENT");
        expense.setAmount(new BigDecimal("9999999999.99")); // NUMERIC(12,2) maximum
        expense.setDate(LocalDate.of(2026, 2, 28));
        int id = expenseRepository.save(expense).getId();

        Expense stored = expenseRepository.findById(id).orElseThrow();
        assertThat(stored.getAmount()).isEqualByComparingTo("9999999999.99");
        assertThat(stored.getDate()).isEqualTo(LocalDate.of(2026, 2, 28));

        budgetRepository.saveAndFlush(budget(user, 12));
        assertThatThrownBy(() -> budgetRepository.saveAndFlush(budget(user, 12)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> userRepository.saveAndFlush(new User(null, "flyway_user", "x", "ROLE_USER")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static MonthlyBudget budget(User user, int month) {
        MonthlyBudget budget = new MonthlyBudget();
        budget.setUser(user);
        budget.setBudgetYear(2026);
        budget.setBudgetMonth(month);
        budget.setAmount(new BigDecimal("1000.00"));
        return budget;
    }
}
