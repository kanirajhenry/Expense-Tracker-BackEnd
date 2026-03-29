package com.kani.expense_tracker.budget.dto;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Value
@Builder
public class BudgetResponse {

    UUID id;
    String name;
    BigDecimal limit;
    BigDecimal spent;
    BigDecimal remaining;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
