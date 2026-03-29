package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.auth.User;
import com.kani.expense_tracker.auth.UserRepository;
import com.kani.expense_tracker.budget.dto.BudgetRequest;
import com.kani.expense_tracker.budget.dto.BudgetResponse;
import com.kani.expense_tracker.budget.dto.BudgetSummaryResponse;
import com.kani.expense_tracker.budget.dto.CategoryBreakdown;
import com.kani.expense_tracker.common.ResourceNotFoundException;
import com.kani.expense_tracker.expense.Expense;
import com.kani.expense_tracker.expense.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class BudgetServiceImpl implements BudgetService {

    private final BudgetRepository budgetRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetFactory budgetFactory;
    private final BudgetMapper budgetMapper;

    @Override
    @Transactional(readOnly = true)
    public List<BudgetResponse> findAll(String username) {
        User user = getUser(username);
        return budgetRepository.findByUserAndDeletedAtIsNull(user).stream()
                .map(b -> budgetMapper.toResponse(b, computeSpent(b)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetResponse findById(UUID id, String username) {
        Budget budget = getBudgetAndCheckOwnership(id, username);
        return budgetMapper.toResponse(budget, computeSpent(budget));
    }

    @Override
    public BudgetResponse create(BudgetRequest request, String username) {
        User user = getUser(username);
        Budget budget = budgetFactory.create(request, user);
        Budget saved = budgetRepository.save(budget);
        return budgetMapper.toResponse(saved, BigDecimal.ZERO);
    }

    @Override
    public BudgetResponse update(UUID id, BudgetRequest request, String username) {
        Budget budget = getBudgetAndCheckOwnership(id, username);
        budget.setName(request.getName());
        budget.setLimitAmount(request.getLimit());
        Budget saved = budgetRepository.save(budget);
        return budgetMapper.toResponse(saved, computeSpent(saved));
    }

    @Override
    public void delete(UUID id, String username) {
        Budget budget = getBudgetAndCheckOwnership(id, username);
        budget.setDeletedAt(LocalDateTime.now());
        budgetRepository.save(budget);
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetSummaryResponse getSummary(UUID id, String username) {
        Budget budget = getBudgetAndCheckOwnership(id, username);
        BigDecimal spent = computeSpent(budget);
        List<Expense> expenses = expenseRepository.findByBudgetAndDeletedAtIsNull(budget);
        List<CategoryBreakdown> breakdown = budgetMapper.toCategoryBreakdown(expenses);
        return budgetMapper.toSummary(budget, spent, breakdown);
    }

    private Budget getBudgetAndCheckOwnership(UUID id, String username) {
        Budget budget = budgetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found: " + id));
        if (!budget.getUser().getUsername().equals(username)) {
            throw new AccessDeniedException("Access denied");
        }
        return budget;
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private BigDecimal computeSpent(Budget budget) {
        return expenseRepository.sumAmountByBudgetAndDeletedAtIsNull(budget)
                .orElse(BigDecimal.ZERO);
    }
}
