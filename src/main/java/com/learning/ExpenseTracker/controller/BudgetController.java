package com.learning.ExpenseTracker.controller;

import com.learning.ExpenseTracker.dto.BudgetDTO;
import com.learning.ExpenseTracker.dto.BudgetRequestDTO;
import com.learning.ExpenseTracker.service.BudgetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(
        name = "Budget Management",
        description = "APIs for managing the authenticated user's monthly budgets (one per month)"
)
@RestController
@RequestMapping("/budgets")
public class BudgetController {

    private final BudgetService service;

    public BudgetController(BudgetService service) {
        this.service = service;
    }

    @Operation(summary = "List Budgets", description = "All budgets of the user, newest month first.")
    @GetMapping
    public ResponseEntity<List<BudgetDTO>> getBudgets() {
        return ResponseEntity.ok(service.getBudgets());
    }

    @Operation(summary = "Get Budget For Month")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Budget found"),
            @ApiResponse(responseCode = "400", description = "Invalid year or month"),
            @ApiResponse(responseCode = "404", description = "No budget set for that month")
    })
    @GetMapping("/{year}/{month}")
    public ResponseEntity<BudgetDTO> getBudget(@PathVariable int year, @PathVariable int month) {
        return ResponseEntity.ok(service.getBudget(year, month));
    }

    @Operation(
            summary = "Create Or Update Budget",
            description = "Sets the budget for the given month, creating it or replacing the existing amount."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Budget saved"),
            @ApiResponse(responseCode = "400", description = "Invalid year, month or amount")
    })
    @PutMapping("/{year}/{month}")
    public ResponseEntity<BudgetDTO> saveBudget(
            @PathVariable int year,
            @PathVariable int month,
            @RequestBody @Valid BudgetRequestDTO request) {
        return ResponseEntity.ok(service.upsertBudget(year, month, request.getAmount()));
    }

    @Operation(summary = "Delete Budget")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Budget deleted"),
            @ApiResponse(responseCode = "404", description = "No budget set for that month")
    })
    @DeleteMapping("/{year}/{month}")
    public ResponseEntity<String> deleteBudget(@PathVariable int year, @PathVariable int month) {
        service.deleteBudget(year, month);
        return ResponseEntity.ok("Budget deleted successfully");
    }
}
