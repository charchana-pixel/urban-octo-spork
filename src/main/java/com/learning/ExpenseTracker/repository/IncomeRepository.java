package com.learning.ExpenseTracker.repository;

import com.learning.ExpenseTracker.entity.Income;
import com.learning.ExpenseTracker.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Every query is scoped to a user. Date ranges are start-inclusive, end-exclusive.
 */
@Repository
public interface IncomeRepository extends JpaRepository<Income, Integer> {

    Optional<Income> findByIdAndUser(Integer id, User user);

    Page<Income> findByUser(User user, Pageable pageable);

    Page<Income> findByUserAndDateGreaterThanEqualAndDateLessThan(
            User user, LocalDate start, LocalDate endExclusive, Pageable pageable);

    long countByUser(User user);

    @Query("select upper(i.category) as category, sum(i.amount) as total, count(i) as entryCount "
            + "from Income i where i.user = :user and i.date >= :start and i.date < :end "
            + "group by upper(i.category)")
    List<CategoryTotal> sumByCategory(@Param("user") User user,
                                      @Param("start") LocalDate start,
                                      @Param("end") LocalDate end);

    @Query("select extract(year from i.date) as periodYear, extract(month from i.date) as periodMonth, "
            + "sum(i.amount) as total "
            + "from Income i where i.user = :user and i.date >= :start and i.date < :end "
            + "group by extract(year from i.date), extract(month from i.date)")
    List<MonthTotal> sumByMonth(@Param("user") User user,
                                @Param("start") LocalDate start,
                                @Param("end") LocalDate end);
}
