package com.learning.ExpenseTracker.repository;

import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Every query is scoped to a user. Do not add unscoped finders.
 */
@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Integer> {

    List<Expense> findByUser(User user);

    Page<Expense> findByUser(User user, Pageable pageable);

    Optional<Expense> findByIdAndUser(Integer id, User user);

    List<Expense> findByUserAndCategoryIgnoreCase(User user, String category);

    List<Expense> findByUserAndTitle(User user, String title);

    List<Expense> findByUserAndTitleContainingIgnoreCase(User user, String title);

    List<Expense> findByUserAndAmountGreaterThan(User user, BigDecimal amount);

    List<Expense> findByUserAndAmountLessThan(User user, BigDecimal amount);

    List<Expense> findByUserAndDateBetween(User user, LocalDate startDate, LocalDate endDate);

    List<Expense> findByUserAndCategoryIgnoreCaseAndAmountGreaterThan(
            User user, String category, BigDecimal amount);

    @Query("select e from Expense e where e.user = :user "
            + "and (upper(e.category) = upper(:category) or e.title = :title)")
    List<Expense> findByUserAndCategoryOrTitle(@Param("user") User user,
                                               @Param("category") String category,
                                               @Param("title") String title);

    List<Expense> findByUserOrderByAmountDesc(User user);

    List<Expense> findByUserOrderByDateAsc(User user);

    // --- Aggregates for dashboard (start inclusive, end exclusive) ---

    @Query("select upper(e.category) as category, sum(e.amount) as total, count(e) as entryCount "
            + "from Expense e where e.user = :user and e.date >= :start and e.date < :end "
            + "group by upper(e.category)")
    List<CategoryTotal> sumByCategory(@Param("user") User user,
                                      @Param("start") LocalDate start,
                                      @Param("end") LocalDate end);

    @Query("select extract(year from e.date) as periodYear, extract(month from e.date) as periodMonth, "
            + "sum(e.amount) as total "
            + "from Expense e where e.user = :user and e.date >= :start and e.date < :end "
            + "group by extract(year from e.date), extract(month from e.date)")
    List<MonthTotal> sumByMonth(@Param("user") User user,
                                @Param("start") LocalDate start,
                                @Param("end") LocalDate end);
}
