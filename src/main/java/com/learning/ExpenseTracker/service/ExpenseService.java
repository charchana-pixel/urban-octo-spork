package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.ExpenseDTO;
import com.learning.ExpenseTracker.dto.ExpenseSummaryDTO;
import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.ExpenseNotFoundException;
import com.learning.ExpenseTracker.exception.InvalidRequestException;
import com.learning.ExpenseTracker.exception.UserNotFoundException;
import com.learning.ExpenseTracker.mapper.ExpenseMapper;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class ExpenseService {

    private static final Logger logger =
            LoggerFactory.getLogger(ExpenseService.class);

    static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "title", "category", "amount", "date");
    static final int MAX_PAGE_SIZE = 100;

    private final ExpenseRepository repo;
    private final ExpenseMapper expenseMapper;
    private final UserRepository userRepository;

    public ExpenseService(
            ExpenseRepository repo,
            ExpenseMapper expenseMapper,
            UserRepository userRepository) {

        this.repo = repo;
        this.expenseMapper = expenseMapper;
        this.userRepository = userRepository;
    }

    // ---------------------------------------------------------------
    // CRUD (always scoped to the authenticated user)
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public ExpenseDTO getExpenseById(int id) {

        User user = getCurrentUser();

        logger.info("Fetching expense {} for user '{}'.", id, user.getUsername());

        return expenseMapper.toDTO(findOwnedExpense(id, user));
    }

    public void addExpense(ExpenseDTO expenseDTO) {

        User user = getCurrentUser();

        Expense expense = expenseMapper.toEntity(expenseDTO);

        // Never trust a client supplied id on create (prevents overwriting other rows).
        expense.setId(0);
        expense.setCategory(normalizeCategory(expenseDTO.getCategory()));
        expense.setUser(user);

        repo.save(expense);

        logger.info("Expense added for user '{}'.", user.getUsername());
    }

    public void updateExpense(ExpenseDTO expenseDTO) {

        User user = getCurrentUser();

        Expense existing = findOwnedExpense(expenseDTO.getId(), user);

        existing.setTitle(expenseDTO.getTitle());
        existing.setCategory(normalizeCategory(expenseDTO.getCategory()));
        existing.setAmount(expenseDTO.getAmount());
        existing.setDate(expenseDTO.getDate());

        repo.save(existing);

        logger.info("Expense {} updated for user '{}'.",
                expenseDTO.getId(), user.getUsername());
    }

    public void deleteExpense(int id) {

        User user = getCurrentUser();

        repo.delete(findOwnedExpense(id, user));

        logger.info("Expense {} deleted for user '{}'.", id, user.getUsername());
    }

    // ---------------------------------------------------------------
    // Pagination
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<ExpenseDTO> getExpenses(int page,
                                        int size,
                                        String sortBy,
                                        String direction) {

        if (page < 0) {
            throw new InvalidRequestException("Page index must not be negative.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException(
                    "Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new InvalidRequestException(
                    "Invalid sort field. Allowed: " + String.join(", ", ALLOWED_SORT_FIELDS.stream().sorted().toList()));
        }
        if (direction == null
                || !(direction.equalsIgnoreCase("asc") || direction.equalsIgnoreCase("desc"))) {
            throw new InvalidRequestException("Sort direction must be 'asc' or 'desc'.");
        }

        User user = getCurrentUser();

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return repo.findByUser(user, pageable).map(expenseMapper::toDTO);
    }

    // ---------------------------------------------------------------
    // Filters (all user scoped)
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpensesByCategory(String category) {
        return expenseMapper.toDTOList(
                repo.findByUserAndCategoryIgnoreCase(
                        getCurrentUser(), normalizeCategory(category)));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByTitle(String title) {
        return expenseMapper.toDTOList(
                repo.findByUserAndTitle(getCurrentUser(), requireText(title, "Title")));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByAmountGreaterThan(BigDecimal amount) {
        requireNonNegative(amount);
        return expenseMapper.toDTOList(
                repo.findByUserAndAmountGreaterThan(getCurrentUser(), amount));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByAmountLessThan(BigDecimal amount) {
        requireNonNegative(amount);
        return expenseMapper.toDTOList(
                repo.findByUserAndAmountLessThan(getCurrentUser(), amount));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByDateBetween(LocalDate startDate,
                                                    LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidRequestException("Start date and end date are required.");
        }
        if (startDate.isAfter(endDate)) {
            throw new InvalidRequestException("Start date must not be after end date.");
        }
        return expenseMapper.toDTOList(
                repo.findByUserAndDateBetween(getCurrentUser(), startDate, endDate));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByTitleContaining(String title) {
        return expenseMapper.toDTOList(
                repo.findByUserAndTitleContainingIgnoreCase(
                        getCurrentUser(), requireText(title, "Title")));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByCategoryIgnoreCase(String category) {
        return getExpensesByCategory(category);
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByCategoryAndAmountGreaterThan(
            String category,
            BigDecimal amount) {
        requireNonNegative(amount);
        return expenseMapper.toDTOList(
                repo.findByUserAndCategoryIgnoreCaseAndAmountGreaterThan(
                        getCurrentUser(), normalizeCategory(category), amount));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseByCategoryOrTitle(
            String category,
            String title) {
        return expenseMapper.toDTOList(
                repo.findByUserAndCategoryOrTitle(
                        getCurrentUser(),
                        normalizeCategory(category),
                        requireText(title, "Title")));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpenseOrderByAmountDesc() {
        return expenseMapper.toDTOList(
                repo.findByUserOrderByAmountDesc(getCurrentUser()));
    }

    @Transactional(readOnly = true)
    public List<ExpenseDTO> getExpensesOrderByDateAsc() {
        return expenseMapper.toDTOList(
                repo.findByUserOrderByDateAsc(getCurrentUser()));
    }

    // ---------------------------------------------------------------
    // Summary
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public ExpenseSummaryDTO getExpenseSummary() {

        User user = getCurrentUser();

        List<Expense> expenses = repo.findByUser(user);

        LocalDate today = LocalDate.now();

        BigDecimal totalSpending = BigDecimal.ZERO;
        BigDecimal thisMonth = BigDecimal.ZERO;

        Map<String, BigDecimal> categoryBreakdown = new LinkedHashMap<>();
        Map<String, BigDecimal> monthlySpending = new LinkedHashMap<>();

        for (Month month : Month.values()) {
            monthlySpending.put(monthLabel(month), BigDecimal.ZERO);
        }

        for (Expense expense : expenses) {

            BigDecimal amount = expense.getAmount();
            LocalDate date = expense.getDate();

            totalSpending = totalSpending.add(amount);

            categoryBreakdown.merge(
                    normalizeCategory(expense.getCategory()), amount, BigDecimal::add);

            if (date != null && date.getYear() == today.getYear()) {
                monthlySpending.merge(monthLabel(date.getMonth()), amount, BigDecimal::add);

                if (date.getMonth() == today.getMonth()) {
                    thisMonth = thisMonth.add(amount);
                }
            }
        }

        logger.info("Expense summary calculated for user '{}'. Transactions={}",
                user.getUsername(), expenses.size());

        return new ExpenseSummaryDTO(
                totalSpending,
                thisMonth,
                expenses.size(),
                categoryBreakdown,
                monthlySpending
        );
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    /** Trim, collapse whitespace and upper-case; blank/null becomes OTHERS. */
    static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "OTHERS";
        }
        return category.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    private static String monthLabel(Month month) {
        String name = month.name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(field + " must not be blank.");
        }
        return value.trim();
    }

    private static void requireNonNegative(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new InvalidRequestException("Amount must be zero or greater.");
        }
    }

    private Expense findOwnedExpense(int id, User user) {
        // Another user's expense is reported as "not found" so ids cannot be probed.
        return repo.findByIdAndUser(id, user)
                .orElseThrow(() -> new ExpenseNotFoundException("Expense not found."));
    }

    private User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UserNotFoundException("Authentication required.");
        }

        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new UserNotFoundException("Authenticated user no longer exists."));
    }
}
