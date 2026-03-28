# Feature: Generate Expense Summaries

Maps to iOS **SummaryModule**.

## SOLID + TDD Notes

- `SummaryService` is an **interface**; `SummaryServiceImpl` depends on `BudgetReader` + `ExpenseRepository` — not concrete classes (D)
- Alert threshold logic uses the **Strategy pattern** — `List<AlertStrategy>` injected via constructor; new thresholds don't touch `SummaryServiceImpl` (O)
- `SummaryServiceImpl` has one reason to change: summary aggregation rules (S)
- `AlertStrategy`, `TrendCalculator`, `CategoryAggregator` are segregated responsibilities (S, I)
- Tests drive the design — write `SummaryServiceTest` before `SummaryServiceImpl`

## TDD Order for This Module

```
1. Write AlertStrategy interface + WarningAlertStrategy + CriticalAlertStrategy
2. Write AlertStrategyTest — boundary value tests — RED → GREEN (pure unit)
3. Write SummaryService interface
4. Write SummaryServiceTest — one test per scenario — RED
5. Implement SummaryServiceImpl — GREEN
6. Write SummaryControllerTest — RED
7. Implement SummaryController — GREEN
8. ./mvnw test — full suite green
```

## Query Parameters

| Param    | Type      | Used By                         |
|----------|-----------|---------------------------------|
| from     | LocalDate | range, monthly filter           |
| to       | LocalDate | range endpoint                  |
| budgetId | UUID      | filter to one budget            |
| year     | int       | monthly breakdown               |
| month    | int       | monthly breakdown (1–12)        |
| months   | int       | trend window (default 6)        |

---

## Scenario 1: Overall summary

**Test name:** `getSummary_withExpensesAndBudgets_computesTotalsCorrectly`

**Given** an authenticated user with 4 budgets (total limit $2000) and expenses totalling $1240.50
**When** `GET /api/summary`
**Then** `200 OK` with:
```json
{
  "totalExpenses": 1240.50,
  "totalBudget": 2000.00,
  "totalRemaining": 759.50,
  "expenseCount": 23,
  "budgetCount": 4,
  "percentUsed": 62.0
}
```
**And** `percentUsed = (totalExpenses / totalBudget) * 100`, rounded to 1 decimal

**Service unit test:**
```java
when(budgetRepository.findByUserAndDeletedAtIsNull(testUser)).thenReturn(budgets);
when(expenseRepository.findByUserAndDeletedAtIsNull(testUser)).thenReturn(expenses);
SummaryResponse result = summaryService.getSummary("testuser");
assertThat(result.getPercentUsed()).isEqualByComparingTo(new BigDecimal("62.0"));
```

---

## Scenario 2: Monthly summary

**Test name:** `getMonthlySummary_forMarch2024_returnsCorrectCategoryBreakdown`

**Given** an authenticated user with Food ($220, 5 expenses) and Transport ($210, 3 expenses) in March 2024
**When** `GET /api/summary/monthly?year=2024&month=3`
**Then** `200 OK` with:
```json
{
  "year": 2024,
  "month": 3,
  "totalSpent": 430.00,
  "expenseCount": 8,
  "categories": [
    { "category": "Food", "amount": 220.00, "count": 5 },
    { "category": "Transport", "amount": 210.00, "count": 3 }
  ]
}
```
**And** categories ordered by `amount DESC`

---

## Scenario 3: Custom date range

**Test name:** `getRangeSummary_forQ1_2024_aggregatesCorrectly`

**Given** an authenticated user with expenses across Q1 2024
**When** `GET /api/summary/range?from=2024-01-01&to=2024-03-31`
**Then** `200 OK` with aggregated Q1 totals
**And** expenses outside the date range are excluded

**Test name:** `getRangeSummary_whenFromAfterTo_returns400`

**When** `GET /api/summary/range?from=2024-03-31&to=2024-01-01`
**Then** `400 Bad Request` with validation error

---

## Scenario 4: Spending by category

**Test name:** `getByCategory_withMultipleCategories_ordersbyAmountDesc`

**Given** an authenticated user with total spend $1240 across Food ($540) and Transport ($320)
**When** `GET /api/summary/by-category`
**Then** `200 OK` with categories ordered by `amount DESC`:
```json
[
  { "category": "Food", "amount": 540.00, "count": 12, "percent": 43.5 },
  { "category": "Transport", "amount": 320.00, "count": 8, "percent": 25.8 }
]
```
**And** `percent = (categoryAmount / totalSpend) * 100`

**Service unit test:**
```java
var result = summaryService.getByCategory("testuser");
assertThat(result.get(0).getCategory()).isEqualTo("Food");
assertThat(result.get(0).getPercent()).isEqualByComparingTo(new BigDecimal("43.5"));
```

---

## Scenario 5: Budget-wise spending

**Test name:** `getByBudget_withThreeBudgets_includesPercentUsedPerBudget`

**Given** an authenticated user with 3 budgets, each with different spend rates
**When** `GET /api/summary/by-budget`
**Then** `200 OK` with per-budget breakdown:
```json
[
  {
    "budgetId": "abc-123",
    "budgetName": "Groceries",
    "limit": 500.00,
    "spent": 320.00,
    "remaining": 180.00,
    "percentUsed": 64.0,
    "expenseCount": 7
  }
]
```
**And** `SummaryServiceImpl` uses `BudgetReader` interface, not `BudgetRepository` directly (Dependency Inversion)

---

## Scenario 6: Spending trends

**Test name:** `getTrends_withDefaultSixMonths_includesEmptyMonths`

**Given** an authenticated user with expenses in 4 of the last 6 months
**When** `GET /api/summary/trends?months=6`
**Then** `200 OK` with 6 entries:
```json
[
  { "year": 2024, "month": 1, "totalSpent": 380.00 },
  { "year": 2024, "month": 2, "totalSpent": 0.00 },
  ...
]
```
**And** months with no expenses appear with `totalSpent: 0` (not omitted)
**And** default `months` is 6 if param not provided

**Service unit test:**
```java
var result = summaryService.getTrends("testuser", 6);
assertThat(result).hasSize(6);
assertThat(result).allSatisfy(t -> assertThat(t.getTotalSpent()).isNotNull());
```

---

## Scenario 7: Spending alerts (Strategy Pattern)

**Test name:** `getAlerts_withBudgetAt98Percent_returnsWarningAlert`
**Test name:** `getAlerts_withBudgetAt100Percent_returnsCriticalAlert`
**Test name:** `getAlerts_withBudgetAt79Percent_returnsEmpty`

**Given** a `WarningAlertStrategy` (>= 80%, < 100%) and `CriticalAlertStrategy` (>= 100%)
**And** an authenticated user with:
  - Budget A: $490 of $500 spent (98% → WARNING)
  - Budget B: $500 of $500 spent (100% → CRITICAL)
  - Budget C: $390 of $500 spent (78% → excluded)

**When** `GET /api/summary/alerts`
**Then** `200 OK` with Budget A and B only:
```json
[
  { "budgetName": "Groceries", "percentUsed": 98.0, "alertLevel": "WARNING" },
  { "budgetName": "Transport", "percentUsed": 100.0, "alertLevel": "CRITICAL" }
]
```
**And** Budget C is not in the response

**Strategy unit tests (write first):**
```java
// WarningAlertStrategy
assertThat(warning.applies(new BigDecimal("80"))).isTrue();
assertThat(warning.applies(new BigDecimal("79.99"))).isFalse();
assertThat(warning.applies(new BigDecimal("100"))).isFalse();

// CriticalAlertStrategy
assertThat(critical.applies(new BigDecimal("100"))).isTrue();
assertThat(critical.applies(new BigDecimal("99.99"))).isFalse();
assertThat(critical.applies(new BigDecimal("150"))).isTrue();
```

**Service unit test (inject strategies via constructor):**
```java
var strategies = List.of(new WarningAlertStrategy(), new CriticalAlertStrategy());
var summaryService = new SummaryServiceImpl(budgetReader, expenseRepository, strategies);
var alerts = summaryService.getAlerts("testuser");
assertThat(alerts).hasSize(2);
assertThat(alerts).extracting(AlertResponse::getAlertLevel)
    .containsExactlyInAnyOrder(AlertLevel.WARNING, AlertLevel.CRITICAL);
```
