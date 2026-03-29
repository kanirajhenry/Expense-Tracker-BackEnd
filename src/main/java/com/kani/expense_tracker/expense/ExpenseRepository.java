package com.kani.expense_tracker.expense;

import com.kani.expense_tracker.budget.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    List<Expense> findByBudgetAndDeletedAtIsNull(Budget budget);

    @Query("SELECT SUM(e.amount) FROM Expense e WHERE e.budget = :budget AND e.deletedAt IS NULL")
    Optional<BigDecimal> sumAmountByBudgetAndDeletedAtIsNull(@Param("budget") Budget budget);
}
