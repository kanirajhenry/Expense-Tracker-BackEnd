package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.budget.dto.BudgetRequest;
import com.kani.expense_tracker.budget.dto.BudgetResponse;

import java.util.UUID;

public interface BudgetWriter {

    BudgetResponse create(BudgetRequest request, String username);

    BudgetResponse update(UUID id, BudgetRequest request, String username);

    void delete(UUID id, String username);
}
