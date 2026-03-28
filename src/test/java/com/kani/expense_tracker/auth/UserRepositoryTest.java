package com.kani.expense_tracker.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private UserRepository userRepository;

    @Test
    void findByUsername_whenUserExists_returnsUser() {
        em.persist(com.kani.expense_tracker.auth.User.builder()
                .username("kani")
                .password("hashedpassword")
                .build());
        em.flush();

        Optional<com.kani.expense_tracker.auth.User> result = userRepository.findByUsername("kani");

        assertThat(result).isPresent();
        assertThat(result.get().getUsername()).isEqualTo("kani");
    }

    @Test
    void findByUsername_whenUserDoesNotExist_returnsEmpty() {
        Optional<com.kani.expense_tracker.auth.User> result = userRepository.findByUsername("nobody");
        assertThat(result).isEmpty();
    }

    @Test
    void existsByUsername_whenUserExists_returnsTrue() {
        em.persist(com.kani.expense_tracker.auth.User.builder()
                .username("kani")
                .password("hashedpassword")
                .build());
        em.flush();

        assertThat(userRepository.existsByUsername("kani")).isTrue();
    }

    @Test
    void existsByUsername_whenUserDoesNotExist_returnsFalse() {
        assertThat(userRepository.existsByUsername("nobody")).isFalse();
    }
}
