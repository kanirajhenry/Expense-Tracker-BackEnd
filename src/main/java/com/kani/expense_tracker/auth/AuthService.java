package com.kani.expense_tracker.auth;

import com.kani.expense_tracker.auth.dto.AuthRequest;
import com.kani.expense_tracker.auth.dto.AuthResponse;

public interface AuthService {

    AuthResponse register(AuthRequest request);

    AuthResponse login(AuthRequest request);
}
