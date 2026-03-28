package com.kani.expense_tracker.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider();
        // 32-byte key = 256-bit, valid for HS256
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        ReflectionTestUtils.setField(jwtTokenProvider, "secret", secret);
        ReflectionTestUtils.setField(jwtTokenProvider, "expiration", 86400000L);
    }

    @Test
    void generateToken_returnsNonNullToken() {
        String token = jwtTokenProvider.generateToken("testuser");
        assertThat(token).isNotBlank();
    }

    @Test
    void extractUsername_returnsCorrectSubject() {
        String token = jwtTokenProvider.generateToken("testuser");
        assertThat(jwtTokenProvider.extractUsername(token)).isEqualTo("testuser");
    }

    @Test
    void isTokenValid_withValidTokenAndMatchingUser_returnsTrue() {
        UserDetails user = new User("testuser", "password", List.of());
        String token = jwtTokenProvider.generateToken("testuser");
        assertThat(jwtTokenProvider.isTokenValid(token, user)).isTrue();
    }

    @Test
    void isTokenValid_withValidTokenButWrongUser_returnsFalse() {
        UserDetails user = new User("otheruser", "password", List.of());
        String token = jwtTokenProvider.generateToken("testuser");
        assertThat(jwtTokenProvider.isTokenValid(token, user)).isFalse();
    }

    @Test
    void isTokenValid_withExpiredToken_returnsFalse() {
        ReflectionTestUtils.setField(jwtTokenProvider, "expiration", -1000L);
        UserDetails user = new User("testuser", "password", List.of());
        String token = jwtTokenProvider.generateToken("testuser");
        assertThat(jwtTokenProvider.isTokenValid(token, user)).isFalse();
    }

    @Test
    void isTokenValid_withTamperedToken_returnsFalse() {
        UserDetails user = new User("testuser", "password", List.of());
        String token = jwtTokenProvider.generateToken("testuser");
        String tampered = token.substring(0, token.length() - 4) + "XXXX";
        assertThat(jwtTokenProvider.isTokenValid(tampered, user)).isFalse();
    }
}
