package com.kani.expense_tracker.budget;

import com.kani.expense_tracker.auth.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class BudgetRepositoryTest {

    @Autowired TestEntityManager em;
    @Autowired BudgetRepository budgetRepository;

    @Test
    void findByUserAndDeletedAtIsNull_excludesSoftDeleted() {
        User user = em.persistAndFlush(User.builder().username("repouser").password("pw").build());

        Budget active = em.persistAndFlush(
                Budget.builder().name("Active").limitAmount(new BigDecimal("500")).user(user).build());

        Budget deleted = em.persistFlushFind(
                Budget.builder().name("Deleted").limitAmount(new BigDecimal("200")).user(user).build());
        deleted.setDeletedAt(LocalDateTime.now());
        em.persistAndFlush(deleted);

        List<Budget> result = budgetRepository.findByUserAndDeletedAtIsNull(user);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Active");
    }

    @Test
    void findByUserAndDeletedAtIsNull_excludesOtherUsersBudgets() {
        User userA = em.persistAndFlush(User.builder().username("userA").password("pw").build());
        User userB = em.persistAndFlush(User.builder().username("userB").password("pw").build());

        em.persistAndFlush(Budget.builder().name("A-Budget").limitAmount(new BigDecimal("500")).user(userA).build());
        em.persistAndFlush(Budget.builder().name("B-Budget").limitAmount(new BigDecimal("300")).user(userB).build());

        List<Budget> result = budgetRepository.findByUserAndDeletedAtIsNull(userA);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("A-Budget");
    }
}
