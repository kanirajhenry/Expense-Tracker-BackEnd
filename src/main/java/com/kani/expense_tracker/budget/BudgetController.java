package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.budget.dto.BudgetRequest;
import com.kani.expense_tracker.budget.dto.BudgetResponse;
import com.kani.expense_tracker.budget.dto.BudgetSummaryResponse;
import com.kani.expense_tracker.common.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
@Tag(name = "Budgets", description = "Budget management")
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BudgetResponse>>> findAll(Authentication auth) {
        List<BudgetResponse> budgets = budgetService.findAll(auth.getName());
        return ResponseEntity.ok(ApiResponse.success(budgets));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BudgetResponse>> create(
            @Valid @RequestBody BudgetRequest request, Authentication auth) {
        BudgetResponse budget = budgetService.create(request, auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Budget created", budget));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> findById(
            @PathVariable UUID id, Authentication auth) {
        BudgetResponse budget = budgetService.findById(id, auth.getName());
        return ResponseEntity.ok(ApiResponse.success(budget));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody BudgetRequest request,
            Authentication auth) {
        BudgetResponse budget = budgetService.update(id, request, auth.getName());
        return ResponseEntity.ok(ApiResponse.success(budget));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication auth) {
        budgetService.delete(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<ApiResponse<BudgetSummaryResponse>> getSummary(
            @PathVariable UUID id, Authentication auth) {
        BudgetSummaryResponse summary = budgetService.getSummary(id, auth.getName());
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
}
