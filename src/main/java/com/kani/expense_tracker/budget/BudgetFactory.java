package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.auth.User;
import com.kani.expense_tracker.budget.dto.BudgetRequest;
import org.springframework.stereotype.Component;

@Component
public class BudgetFactory {

    public Budget create(BudgetRequest request, User user) {
        return Budget.builder()
                .name(request.getName())
                .limitAmount(request.getLimit())
                .user(user)
                .build();
    }
}
