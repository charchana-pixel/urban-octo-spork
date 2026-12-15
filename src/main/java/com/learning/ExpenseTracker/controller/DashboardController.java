package com.learning.ExpenseTracker.controller;

import com.learning.ExpenseTracker.dto.DashboardSummaryDTO;
import com.learning.ExpenseTracker.dto.MonthlyHistoryDTO;
import com.learning.ExpenseTracker.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(
        name = "Financial Dashboard",
        description = "Monthly financial summary and history for the authenticated user"
)
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @Operation(
            summary = "Monthly Summary",
            description = "Income, expenses, balance, budget status and category breakdowns for a month. "
                    + "year and month default to the current month. "
                    + "Budget fields are null and budgetStatus is NOT_SET when no budget exists."
    )
    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryDTO> getSummary(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return ResponseEntity.ok(service.getSummary(year, month));
    }

    @Operation(
            summary = "Financial History",
            description = "Monthly income, expenses and balance for the last N months (1-12, default 6), "
                    + "oldest first, including months without transactions."
    )
    @GetMapping("/history")
    public ResponseEntity<List<MonthlyHistoryDTO>> getHistory(
            @RequestParam(defaultValue = "6") int months) {
        return ResponseEntity.ok(service.getHistory(months));
    }
}
