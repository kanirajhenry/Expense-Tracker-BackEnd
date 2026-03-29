package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.auth.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    List<Budget> findByUserAndDeletedAtIsNull(User user);
}
