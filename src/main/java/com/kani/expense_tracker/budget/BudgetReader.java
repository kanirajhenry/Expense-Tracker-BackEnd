package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.budget.dto.BudgetResponse;
import com.kani.expense_tracker.budget.dto.BudgetSummaryResponse;

import java.util.List;
import java.util.UUID;

public interface BudgetReader {

    List<BudgetResponse> findAll(String username);

    BudgetResponse findById(UUID id, String username);

    BudgetSummaryResponse getSummary(UUID id, String username);
}
