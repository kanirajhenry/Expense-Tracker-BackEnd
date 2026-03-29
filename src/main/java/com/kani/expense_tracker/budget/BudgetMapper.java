package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.budget.dto.BudgetResponse;
import com.kani.expense_tracker.budget.dto.BudgetSummaryResponse;
import com.kani.expense_tracker.budget.dto.CategoryBreakdown;
import com.kani.expense_tracker.expense.Expense;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class BudgetMapper {

    public BudgetResponse toResponse(Budget budget, BigDecimal spent) {
        BigDecimal remaining = budget.getLimitAmount().subtract(spent);
        return BudgetResponse.builder()
                .id(budget.getId())
                .name(budget.getName())
                .limit(budget.getLimitAmount())
                .spent(spent)
                .remaining(remaining)
                .createdAt(budget.getCreatedAt())
                .updatedAt(budget.getUpdatedAt())
                .build();
    }

    public BudgetSummaryResponse toSummary(Budget budget, BigDecimal spent, List<CategoryBreakdown> breakdown) {
        BigDecimal remaining = budget.getLimitAmount().subtract(spent);
        BigDecimal percentUsed = budget.getLimitAmount().compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : spent.divide(budget.getLimitAmount(), 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"))
                        .setScale(1, RoundingMode.HALF_UP);
        return BudgetSummaryResponse.builder()
                .spent(spent)
                .remaining(remaining)
                .percentUsed(percentUsed)
                .categoryBreakdown(breakdown)
                .build();
    }

    public List<CategoryBreakdown> toCategoryBreakdown(List<Expense> expenses) {
        return expenses.stream()
                .collect(Collectors.groupingBy(
                        Expense::getCategory,
                        Collectors.reducing(BigDecimal.ZERO, Expense::getAmount, BigDecimal::add)
                ))
                .entrySet().stream()
                .map(e -> CategoryBreakdown.builder()
                        .category(e.getKey())
                        .amount(e.getValue())
                        .build())
                .toList();
    }
}
