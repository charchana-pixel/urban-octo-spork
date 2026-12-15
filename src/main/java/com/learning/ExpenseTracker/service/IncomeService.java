package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.IncomeDTO;
import com.learning.ExpenseTracker.entity.Income;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.IncomeNotFoundException;
import com.learning.ExpenseTracker.exception.InvalidRequestException;
import com.learning.ExpenseTracker.mapper.IncomeMapper;
import com.learning.ExpenseTracker.repository.IncomeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@Transactional
public class IncomeService {

    private static final Logger logger = LoggerFactory.getLogger(IncomeService.class);

    static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "title", "category", "amount", "date");
    static final int MAX_PAGE_SIZE = 100;

    private final IncomeRepository repo;
    private final IncomeMapper mapper;
    private final CurrentUserService currentUserService;

    public IncomeService(IncomeRepository repo,
                         IncomeMapper mapper,
                         CurrentUserService currentUserService) {
        this.repo = repo;
        this.mapper = mapper;
        this.currentUserService = currentUserService;
    }

    public IncomeDTO addIncome(IncomeDTO dto) {

        User user = currentUserService.getCurrentUser();

        Income income = mapper.toEntity(dto);

        // Never trust a client supplied id on create.
        income.setId(0);
        income.setCategory(ExpenseService.normalizeCategory(dto.getCategory()));
        income.setUser(user);

        Income saved = repo.save(income);

        logger.info("Income added for user '{}'.", user.getUsername());

        return mapper.toDTO(saved);
    }

    @Transactional(readOnly = true)
    public IncomeDTO getIncomeById(int id) {
        return mapper.toDTO(findOwned(id, currentUserService.getCurrentUser()));
    }

    public IncomeDTO updateIncome(int id, IncomeDTO dto) {

        User user = currentUserService.getCurrentUser();

        Income existing = findOwned(id, user);

        existing.setTitle(dto.getTitle());
        existing.setCategory(ExpenseService.normalizeCategory(dto.getCategory()));
        existing.setAmount(dto.getAmount());
        existing.setDate(dto.getDate());

        logger.info("Income {} updated for user '{}'.", id, user.getUsername());

        return mapper.toDTO(repo.save(existing));
    }

    public void deleteIncome(int id) {

        User user = currentUserService.getCurrentUser();

        repo.delete(findOwned(id, user));

        logger.info("Income {} deleted for user '{}'.", id, user.getUsername());
    }

    /**
     * Paginated list. Optional filters: year (whole year) or year + month.
     * A month without a year is rejected.
     */
    @Transactional(readOnly = true)
    public Page<IncomeDTO> getIncomes(int page, int size, String sortBy, String direction,
                                      Integer year, Integer month) {

        Pageable pageable = buildPageable(page, size, sortBy, direction);

        PeriodSupport.DateRange range = null;
        if (month != null && year == null) {
            throw new InvalidRequestException("Month filter requires a year.");
        }
        if (year != null && month != null) {
            range = PeriodSupport.ofMonth(year, month);
        } else if (year != null) {
            range = PeriodSupport.ofYear(year);
        }

        User user = currentUserService.getCurrentUser();

        Page<Income> result = range == null
                ? repo.findByUser(user, pageable)
                : repo.findByUserAndDateGreaterThanEqualAndDateLessThan(
                user, range.start(), range.endExclusive(), pageable);

        return result.map(mapper::toDTO);
    }

    private static Pageable buildPageable(int page, int size, String sortBy, String direction) {

        if (page < 0) {
            throw new InvalidRequestException("Page index must not be negative.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException(
                    "Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new InvalidRequestException("Invalid sort field. Allowed: "
                    + String.join(", ", ALLOWED_SORT_FIELDS.stream().sorted().toList()));
        }
        if (direction == null
                || !(direction.equalsIgnoreCase("asc") || direction.equalsIgnoreCase("desc"))) {
            throw new InvalidRequestException("Sort direction must be 'asc' or 'desc'.");
        }

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        // Secondary sort keeps pagination stable when the primary values tie.
        if (!sortBy.equals("id")) {
            sort = sort.and(Sort.by("id").ascending());
        }

        return PageRequest.of(page, size, sort);
    }

    private Income findOwned(int id, User user) {
        // Another user's income is reported as "not found" so ids cannot be probed.
        return repo.findByIdAndUser(id, user)
                .orElseThrow(() -> new IncomeNotFoundException("Income not found."));
    }
}
