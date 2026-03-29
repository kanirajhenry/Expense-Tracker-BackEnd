package com.kani.expense_tracker.budget.dto;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class CategoryBreakdown {

    String category;
    BigDecimal amount;
}
