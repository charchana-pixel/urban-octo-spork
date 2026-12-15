package com.learning.ExpenseTracker.repository;

import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Every query is scoped to a user. */
@Repository
public interface MonthlyBudgetRepository extends JpaRepository<MonthlyBudget, Integer> {

    List<MonthlyBudget> findByUserOrderByBudgetYearDescBudgetMonthDesc(User user);

    Optional<MonthlyBudget> findByUserAndBudgetYearAndBudgetMonth(User user, int budgetYear, int budgetMonth);

    long countByUser(User user);
}
