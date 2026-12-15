package com.learning.ExpenseTracker.service;

import com.learning.ExpenseTracker.dto.ExpenseDTO;
import com.learning.ExpenseTracker.entity.Expense;
import com.learning.ExpenseTracker.entity.User;
import com.learning.ExpenseTracker.exception.ExpenseNotFoundException;
import com.learning.ExpenseTracker.exception.InvalidRequestException;
import com.learning.ExpenseTracker.exception.UserNotFoundException;
import com.learning.ExpenseTracker.mapper.ExpenseMapper;
import com.learning.ExpenseTracker.repository.ExpenseRepository;
import com.learning.ExpenseTracker.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository repo;

    @Mock
    private ExpenseMapper expenseMapper;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ExpenseService service;

    private User user;

    @BeforeEach
    void authenticateAsAlice() {
        user = new User(1, "alice", "hash", "USER");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void stubCurrentUser() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
    }

    private ExpenseDTO dto(int id, String category) {
        return new ExpenseDTO(id, "Burger", category,
                new BigDecimal("250.00"), LocalDate.now());
    }

    @Test
    void shouldReturnExpenseWhenOwnedByCurrentUser() {
        stubCurrentUser();
        Expense expense = new Expense();
        ExpenseDTO expected = dto(1, "FOOD");
        when(repo.findByIdAndUser(1, user)).thenReturn(Optional.of(expense));
        when(expenseMapper.toDTO(expense)).thenReturn(expected);

        assertEquals(expected, service.getExpenseById(1));
    }

    @Test
    void shouldThrowNotFoundWhenExpenseMissingOrOwnedByAnotherUser() {
        stubCurrentUser();
        when(repo.findByIdAndUser(100, user)).thenReturn(Optional.empty());

        ExpenseNotFoundException ex = assertThrows(
                ExpenseNotFoundException.class, () -> service.getExpenseById(100));

        assertEquals("Expense not found.", ex.getMessage());
    }

    @Test
    void shouldAddExpenseForCurrentUserWithNormalizedCategoryAndIgnoreClientId() {
        stubCurrentUser();
        ExpenseDTO input = dto(999, "  health care ");
        Expense entity = new Expense();
        entity.setId(999);
        when(expenseMapper.toEntity(input)).thenReturn(entity);

        service.addExpense(input);

        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(repo).save(captor.capture());
        assertEquals(0, captor.getValue().getId());
        assertEquals("HEALTH CARE", captor.getValue().getCategory());
        assertEquals(user, captor.getValue().getUser());
    }

    @Test
    void shouldUpdateOwnedExpenseAndNormalizeCategory() {
        stubCurrentUser();
        Expense existing = new Expense();
        existing.setId(1);
        when(repo.findByIdAndUser(1, user)).thenReturn(Optional.of(existing));

        service.updateExpense(dto(1, "food"));

        verify(repo).save(existing);
        assertEquals("FOOD", existing.getCategory());
        assertEquals(new BigDecimal("250.00"), existing.getAmount());
    }

    @Test
    void shouldNotUpdateAnotherUsersExpense() {
        stubCurrentUser();
        when(repo.findByIdAndUser(5, user)).thenReturn(Optional.empty());

        assertThrows(ExpenseNotFoundException.class,
                () -> service.updateExpense(dto(5, "FOOD")));
        verify(repo, never()).save(any());
    }

    @Test
    void shouldDeleteOwnedExpense() {
        stubCurrentUser();
        Expense existing = new Expense();
        when(repo.findByIdAndUser(1, user)).thenReturn(Optional.of(existing));

        service.deleteExpense(1);

        verify(repo).delete(existing);
    }

    @Test
    void shouldNotDeleteAnotherUsersExpense() {
        stubCurrentUser();
        when(repo.findByIdAndUser(7, user)).thenReturn(Optional.empty());

        assertThrows(ExpenseNotFoundException.class, () -> service.deleteExpense(7));
        verify(repo, never()).delete(any());
    }

    @Test
    void shouldRejectInvalidSortFieldPageAndSize() {
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenses(0, 10, "password", "asc"));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenses(-1, 10, "id", "asc"));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenses(0, 0, "id", "asc"));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenses(0, 1000, "id", "asc"));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenses(0, 10, "id", "sideways"));
    }

    @Test
    void shouldRejectInvalidDateAndAmountRanges() {
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenseByDateBetween(
                        LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenseByAmountGreaterThan(new BigDecimal("-1")));
        assertThrows(InvalidRequestException.class,
                () -> service.getExpenseByAmountLessThan(new BigDecimal("-1")));
    }

    @Test
    void shouldFailWhenAuthenticatedUserDoesNotExist() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.getExpenseById(1));
    }

    @Test
    void shouldNormalizeCategories() {
        assertEquals("FOOD", ExpenseService.normalizeCategory(" food "));
        assertEquals("HEALTH CARE", ExpenseService.normalizeCategory("health   care"));
        assertEquals("OTHERS", ExpenseService.normalizeCategory(" "));
    }
}
