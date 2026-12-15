package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.BudgetDTO;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.BudgetNotFoundException;
import com.learning.ExpenseTracker.mapper.BudgetMapper;
import com.learning.ExpenseTracker.repository.MonthlyBudgetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class BudgetService {

    private static final Logger logger = LoggerFactory.getLogger(BudgetService.class);

    private final MonthlyBudgetRepository repo;
    private final BudgetMapper mapper;
    private final CurrentUserService currentUserService;

    public BudgetService(MonthlyBudgetRepository repo,
                         BudgetMapper mapper,
                         CurrentUserService currentUserService) {
        this.repo = repo;
        this.mapper = mapper;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public List<BudgetDTO> getBudgets() {
        return mapper.toDTOList(
                repo.findByUserOrderByBudgetYearDescBudgetMonthDesc(
                        currentUserService.getCurrentUser()));
    }

    @Transactional(readOnly = true)
    public BudgetDTO getBudget(int year, int month) {
        PeriodSupport.validate(year, month);
        return mapper.toDTO(findOwned(year, month, currentUserService.getCurrentUser()));
    }

    /** Creates the budget for the month, or updates the amount if it already exists. */
    public BudgetDTO upsertBudget(int year, int month, BigDecimal amount) {

        PeriodSupport.validate(year, month);

        User user = currentUserService.getCurrentUser();

        MonthlyBudget budget = repo
                .findByUserAndBudgetYearAndBudgetMonth(user, year, month)
                .orElseGet(() -> {
                    MonthlyBudget created = new MonthlyBudget();
                    created.setUser(user);
                    created.setBudgetYear(year);
                    created.setBudgetMonth(month);
                    return created;
                });

        budget.setAmount(amount);

        logger.info("Budget for {}-{} saved for user '{}'.", year, month, user.getUsername());

        return mapper.toDTO(repo.save(budget));
    }

    public void deleteBudget(int year, int month) {

        PeriodSupport.validate(year, month);

        User user = currentUserService.getCurrentUser();

        repo.delete(findOwned(year, month, user));

        logger.info("Budget for {}-{} deleted for user '{}'.", year, month, user.getUsername());
    }

    private MonthlyBudget findOwned(int year, int month, User user) {
        return repo.findByUserAndBudgetYearAndBudgetMonth(user, year, month)
                .orElseThrow(() -> new BudgetNotFoundException("Budget not found."));
    }
}
