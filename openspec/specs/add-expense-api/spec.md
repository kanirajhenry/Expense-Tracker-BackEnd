# Feature: Add Expense with Validation

Maps to iOS **AddExpenseView**.

## SOLID + TDD Notes

- `AddExpenseService` is a **Facade** — single entry point coordinating validate + create + budget-link (S)
- `AddExpenseService` is an **interface**; controller depends on the abstraction (D)
- `ExpenseValidationService` is a separate, focused interface — only validation logic (S, I)
- Category list is a constant/enum — no DB query needed; changes when product adds categories (O by extension)
- Tests drive the design — write `AddExpenseServiceTest` before implementation

## TDD Order for This Module

```
1. Write AddExpenseService interface + ExpenseValidationService interface
2. Write AddExpenseServiceTest — one test per scenario — all RED
3. Implement AddExpenseServiceImpl (Facade over ExpenseService + BudgetReader) — GREEN
4. Implement ExpenseValidationServiceImpl — GREEN
5. Write AddExpenseControllerTest — RED
6. Implement controller (reuses ExpenseController or thin AddExpenseController) — GREEN
7. ./mvnw test — full suite green
```

---

## Scenario 1: Get available categories

**Test name:** `getCategories_always_returnsStableAlphabeticalList`

**Given** an authenticated user
**When** `GET /api/expenses/categories`
**Then** `200 OK` with fixed sorted list:
```json
["Bills", "Entertainment", "Food", "Health", "Other", "Shopping", "Transport"]
```
**And** list is alphabetically ordered and does not change between calls
**And** no database query is made (constant in code)

**Service unit test:**
```java
List<String> result = addExpenseService.getCategories();
assertThat(result).isSorted();
assertThat(result).contains("Food", "Transport", "Health");
```

---

## Scenario 2: Get budgets for picker

**Test name:** `getBudgetsForPicker_withActiveBudgets_returnsNameAndRemaining`

**Given** an authenticated user with 3 active budgets
**When** iOS AddExpenseView calls `GET /api/budgets` (reuses Budget API)
**Then** `200 OK` with budgets including `id`, `name`, `remaining`
**And** budgets ordered alphabetically by name
**And** `AddExpenseServiceImpl` delegates to `BudgetReader` — no duplication (D)

---

## Scenario 3: Validate expense before save

**Test name:** `validate_withAmountUnderBudget_returnsWillNotExceed`

**Given** an authenticated user with budget `abc-123` (limit $500, current spent $100)
**When** `POST /api/expenses/validate` with:
```json
{
  "amount": 75.00,
  "category": "Food",
  "date": "2024-03-15",
  "budgetId": "abc-123"
}
```
**Then** `200 OK`:
```json
{
  "valid": true,
  "budgetName": "Groceries",
  "budgetRemaining": 400.00,
  "willExceedBudget": false,
  "remainingAfter": 325.00
}
```
**And** no expense is persisted — validate is read-only

**Test name:** `validate_withAmountOverBudget_returnsWillExceedWithNegativeRemaining`

**Given** budget `abc-123` (limit $500, spent $480)
**When** `POST /api/expenses/validate` with `{ "amount": 75.00, ... }`
**Then** `200 OK` with:
```json
{
  "valid": true,
  "willExceedBudget": true,
  "remainingAfter": -55.00
}
```
**And** `valid: true` — iOS decides whether to warn; backend still allows creation

**Service unit test:**
```java
when(budgetReader.findById(budgetId, username)).thenReturn(budgetResponse);
var result = validationService.validate(request, username);
assertThat(result.isWillExceedBudget()).isFalse();
assertThat(result.getRemainingAfter()).isEqualByComparingTo(new BigDecimal("325.00"));
verify(expenseRepository, never()).save(any()); // must not persist
```

---

## Scenario 4: Create expense from form

**Test name:** `addFromForm_withAllFields_persistsAndReturnsBudgetName`

**Given** an authenticated user fills out the complete AddExpenseView form
**When** `POST /api/expenses` with complete valid data
**Then** `201 Created` with:
```json
{
  "id": "xyz-789",
  "amount": 75.00,
  "category": "Food",
  "description": "Weekly groceries",
  "date": "2024-03-15",
  "budgetId": "abc-123",
  "budgetName": "Groceries",
  "createdAt": "2024-03-15T14:30:00"
}
```
**And** `ExpenseFactory.create(request, user, budget)` called once
**And** expense persisted via `expenseRepository.save()`

---

## Scenario 5: Quick add (minimal fields)

**Test name:** `addFromForm_withNoBudgetId_persistsWithNullBudget`

**Given** an authenticated user
**When** `POST /api/expenses` with only required fields:
```json
{
  "amount": 12.50,
  "category": "Food",
  "date": "2024-03-15"
}
```
**Then** `201 Created`
**And** `description` defaults to `""` (empty string, not null)
**And** `budgetId` is `null` in response
**And** no budget lookup is performed

**Service unit test:**
```java
var request = ExpenseRequest.builder().amount(new BigDecimal("12.50")).category("Food")
    .date(LocalDate.of(2024, 3, 15)).build(); // no budgetId
var result = addExpenseService.addFromForm(request, "testuser");
assertThat(result.getBudgetId()).isNull();
verify(budgetRepository, never()).findById(any()); // no budget query
```

---

## Scenario 6: Validation errors on form submit

**Test name:** `addFromForm_withZeroAmountAndBlankCategory_returns400WithThreeFieldErrors`

**When** `POST /api/expenses` with:
```json
{ "amount": 0, "category": "", "date": null }
```
**Then** `400 Bad Request` with field-level errors:
```json
{
  "success": false,
  "message": "Validation failed",
  "errors": [
    { "field": "amount", "message": "must be greater than 0" },
    { "field": "category", "message": "must not be blank" },
    { "field": "date", "message": "must not be null" }
  ]
}
```
**And** `AddExpenseService` is never called
**And** nothing is persisted

---

## Scenario 7: Success and iOS state update

**Test name:** `addFromForm_success_returnsAllFieldsNeededForIOSRefresh`

**Given** expense is created successfully
**When** iOS receives `201 Created`
**Then** response contains `id`, `amount`, `category`, `date`, `budgetId`, `budgetName`
**And** all fields needed for iOS to update local state without a second network call are present
**And** `AddExpenseServiceImpl` returns these via a single `ExpenseResponse` — no extra endpoint needed

**Service unit test verifying response completeness:**
```java
var result = addExpenseService.addFromForm(request, "testuser");
assertThat(result.getId()).isNotNull();
assertThat(result.getBudgetName()).isEqualTo("Groceries");
assertThat(result.getCreatedAt()).isNotNull();
```
