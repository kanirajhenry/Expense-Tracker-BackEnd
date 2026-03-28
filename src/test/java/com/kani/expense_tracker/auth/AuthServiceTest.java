package com.kani.expense_tracker.auth;

import com.kani.expense_tracker.auth.dto.AuthRequest;
import com.kani.expense_tracker.auth.dto.AuthResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;

    @InjectMocks private AuthServiceImpl authService;

    private AuthRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = AuthRequest.builder()
                .username("kani")
                .password("Password1!")
                .build();
    }

    // --- register ---

    @Test
    void register_withNewUsername_savesUserAndReturnsToken() {
        when(userRepository.existsByUsername("kani")).thenReturn(false);
        when(passwordEncoder.encode("Password1!")).thenReturn("$2a$hashed");
        User savedUser = User.builder()
                .username("kani")
                .password("$2a$hashed")
                .build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(jwtTokenProvider.generateToken("kani")).thenReturn("jwt-token");

        AuthResponse result = authService.register(validRequest);

        assertThat(result.getToken()).isEqualTo("jwt-token");
        assertThat(result.getUsername()).isEqualTo("kani");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_withExistingUsername_throwsUsernameAlreadyTakenException() {
        when(userRepository.existsByUsername("kani")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(validRequest))
                .isInstanceOf(UsernameAlreadyTakenException.class)
                .hasMessageContaining("kani");

        verify(userRepository, never()).save(any());
        verify(jwtTokenProvider, never()).generateToken(anyString());
    }

    @Test
    void register_passwordIsStoredHashed_notPlaintext() {
        when(userRepository.existsByUsername("kani")).thenReturn(false);
        when(passwordEncoder.encode("Password1!")).thenReturn("$2a$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateToken("kani")).thenReturn("token");

        authService.register(validRequest);

        verify(passwordEncoder).encode("Password1!");
        verify(userRepository).save(argThat(u -> "$2a$hashed".equals(u.getPassword())));
    }

    // --- login ---

    @Test
    void login_withCorrectCredentials_returnsToken() {
        User existingUser = User.builder()
                .username("kani")
                .password("$2a$hashed")
                .build();
        when(userRepository.findByUsername("kani")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("Password1!", "$2a$hashed")).thenReturn(true);
        when(jwtTokenProvider.generateToken("kani")).thenReturn("jwt-token");

        AuthResponse result = authService.login(validRequest);

        assertThat(result.getToken()).isEqualTo("jwt-token");
        assertThat(result.getUsername()).isEqualTo("kani");
    }

    @Test
    void login_withWrongPassword_throwsBadCredentialsException() {
        User existingUser = User.builder()
                .username("kani")
                .password("$2a$hashed")
                .build();
        when(userRepository.findByUsername("kani")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("Password1!", "$2a$hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(validRequest))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtTokenProvider, never()).generateToken(anyString());
    }

    @Test
    void login_withUnknownUsername_throwsBadCredentialsException() {
        when(userRepository.findByUsername("kani")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(validRequest))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtTokenProvider, never()).generateToken(anyString());
    }
}
