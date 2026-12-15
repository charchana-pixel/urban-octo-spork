package com.learning.ExpenseTracker.controller;

import com.learning.ExpenseTracker.dto.IncomeDTO;
import com.learning.ExpenseTracker.service.IncomeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(
        name = "Income Management",
        description = "APIs for managing the authenticated user's income records"
)
@RestController
@RequestMapping("/incomes")
public class IncomeController {

    private final IncomeService service;

    public IncomeController(IncomeService service) {
        this.service = service;
    }

    @Operation(
            summary = "Add Income",
            description = "Creates an income record. Category is normalized to upper case "
                    + "(e.g. SALARY, FREELANCE, BONUS, BUSINESS, INVESTMENT, OTHERS)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Income created"),
            @ApiResponse(responseCode = "400", description = "Invalid input data")
    })
    @PostMapping
    public ResponseEntity<IncomeDTO> addIncome(@RequestBody @Valid IncomeDTO incomeDTO) {
        return new ResponseEntity<>(service.addIncome(incomeDTO), HttpStatus.CREATED);
    }

    @Operation(
            summary = "List Incomes",
            description = "Paginated and sorted incomes of the authenticated user. "
                    + "Optional filters: year (whole year) or year + month. "
                    + "size: 1-100; sortBy: id, title, category, amount, date; direction: asc or desc."
    )
    @GetMapping
    public ResponseEntity<Page<IncomeDTO>> getIncomes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "date") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {

        return ResponseEntity.ok(
                service.getIncomes(page, size, sortBy, direction, year, month));
    }

    @Operation(summary = "Get Income By ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Income found"),
            @ApiResponse(responseCode = "404", description = "Income not found")
    })
    @GetMapping("/{id}")
    public ResponseEntity<IncomeDTO> getIncomeById(@PathVariable int id) {
        return ResponseEntity.ok(service.getIncomeById(id));
    }

    @Operation(summary = "Update Income")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Income updated"),
            @ApiResponse(responseCode = "400", description = "Invalid input data"),
            @ApiResponse(responseCode = "404", description = "Income not found")
    })
    @PutMapping("/{id}")
    public ResponseEntity<IncomeDTO> updateIncome(
            @PathVariable int id,
            @RequestBody @Valid IncomeDTO incomeDTO) {
        return ResponseEntity.ok(service.updateIncome(id, incomeDTO));
    }

    @Operation(summary = "Delete Income")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Income deleted"),
            @ApiResponse(responseCode = "404", description = "Income not found")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteIncome(@PathVariable int id) {
        service.deleteIncome(id);
        return ResponseEntity.ok("Income deleted successfully");
    }
}
