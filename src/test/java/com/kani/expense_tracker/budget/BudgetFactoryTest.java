package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.auth.User;
import com.kani.expense_tracker.budget.dto.BudgetRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetFactoryTest {

    private final BudgetFactory factory = new BudgetFactory();

    @Test
    void create_mapsNameAndLimitFromRequest() {
        User user = User.builder().username("kani").password("pw").build();
        BudgetRequest request = BudgetRequest.builder()
                .name("Groceries")
                .limit(new BigDecimal("500.00"))
                .build();

        Budget budget = factory.create(request, user);

        assertThat(budget.getName()).isEqualTo("Groceries");
        assertThat(budget.getLimitAmount()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(budget.getUser()).isEqualTo(user);
    }

    @Test
    void create_linksCorrectUser() {
        User user = User.builder().username("kani").password("pw").build();
        BudgetRequest request = BudgetRequest.builder()
                .name("Transport")
                .limit(new BigDecimal("200.00"))
                .build();

        Budget budget = factory.create(request, user);

        assertThat(budget.getUser().getUsername()).isEqualTo("kani");
    }
}
