# Feature: Manage Expenses

Maps to iOS **ExpenseModule**.

## SOLID + TDD Notes

- `ExpenseService` is an **interface** — `ExpenseController` depends on the abstraction (D)
- `ExpenseFactory` owns entity construction — keeps `ExpenseServiceImpl` focused on rules (S)
- Filtering (by budget, category, date) uses a **Specification/Strategy** approach — no if-else chains in service (O)
- `ExpenseServiceImpl` has one reason to change: expense business rules (S)
- Tests drive the design — write `ExpenseServiceTest` before `ExpenseServiceImpl`

## TDD Order for This Module

```
1. Write ExpenseService interface (all method signatures from scenarios below)
2. Write ExpenseServiceTest — one test per scenario — all RED
3. Implement ExpenseServiceImpl — GREEN
4. Extract ExpenseFactory, ExpenseMapper — REFACTOR
5. Write ExpenseControllerTest — RED
6. Implement ExpenseController — GREEN
7. Write ExpenseRepositoryTest (custom queries + filter queries) — RED → GREEN
8. ./mvnw test — full suite green
```

## Data Model

| Field       | Type          | Notes                                      |
|-------------|---------------|--------------------------------------------|
| id          | UUID          | Auto-generated                             |
| amount      | BigDecimal    | > 0, required                              |
| category    | String        | Required; from allowed-categories list     |
| description | String        | Optional, max 255 chars                    |
| date        | LocalDate     | Required; date of expense                  |
| budgetId    | UUID          | Optional FK to Budget                      |
| createdAt   | LocalDateTime | Auto-set on create                         |
| updatedAt   | LocalDateTime | Auto-set on update                         |

---

## Scenario 1: List all expenses

**Test name:** `findAll_withThreeExpenses_returnsOnlyUserExpensesOrderedByDateDesc`

**Given** an authenticated user with 3 expenses
**When** `GET /api/expenses`
**Then** `200 OK` with array of 3 expense objects
**And** results are ordered by `date DESC`
**And** only expenses belonging to current user are returned
**And** soft-deleted expenses are excluded

**Service unit test:**
```java
when(expenseRepository.findByUserAndDeletedAtIsNullOrderByDateDesc(testUser))
    .thenReturn(List.of(e3, e2, e1));
List<ExpenseResponse> result = expenseService.findAll("testuser", null, null, null);
assertThat(result).extracting(ExpenseResponse::getId).containsExactly(e3.getId(), e2.getId(), e1.getId());
```

---

## Scenario 2: Filter by budget

**Test name:** `findAll_withBudgetIdFilter_returnsOnlyBudgetExpenses`

**Given** an authenticated user with expenses in budget A and budget B
**When** `GET /api/expenses?budgetId=<budgetA-id>`
**Then** `200 OK` with only expenses linked to budget A
**And** budget B expenses are excluded

---

## Scenario 3: Filter by category and date range

**Test name:** `findAll_withCategoryAndDateRange_returnsMatchingExpenses`

**Given** an authenticated user with Food and Transport expenses across different months
**When** `GET /api/expenses?category=Food&from=2024-01-01&to=2024-01-31`
**Then** `200 OK` with only Food expenses in January 2024
**And** all three filter params (`budgetId`, `category`, `from`/`to`) are combinable
**And** params are individually optional

---

## Scenario 4: Create expense

**Test name:** `create_withBudgetId_linksExpenseAndUpdatesBudgetSpent`

**Given** an authenticated user with budget `abc-123` (limit $500, spent $100)
**When** `POST /api/expenses` with:
```json
{
  "amount": 42.50,
  "category": "Food",
  "description": "Lunch",
  "date": "2024-03-15",
  "budgetId": "abc-123"
}
```
**Then** `201 Created` with the created expense
**And** `ExpenseFactory.create(request, user, budget)` is called once
**And** expense is persisted linked to user and budget
**And** `budgetId` in response matches `abc-123`

**Service unit test:**
```java
when(expenseFactory.create(request, testUser, budget)).thenReturn(expense);
when(expenseRepository.save(expense)).thenReturn(expense);
ExpenseResponse result = expenseService.create(request, "testuser");
assertThat(result.getBudgetId()).isEqualTo(budget.getId());
verify(expenseRepository).save(expense);
```

---

## Scenario 5: Get expense by ID

**Test name:** `findById_withOwnedExpense_returnsExpenseDetails`

**Given** an authenticated user who owns expense `xyz-456`
**When** `GET /api/expenses/xyz-456`
**Then** `200 OK` with full expense details including all fields

---

## Scenario 6: Update expense

**Test name:** `update_withChangedAmount_persistsNewAmount`

**Given** an authenticated user who owns expense `xyz-456` (amount $30 on budget `abc-123`)
**When** `PUT /api/expenses/xyz-456` with `{ "amount": 55.00, ... }`
**Then** `200 OK` with updated expense
**And** `updatedAt` is refreshed
**And** `expenseRepository.save()` is called with the new amount

---

## Scenario 7: Delete expense

**Test name:** `delete_withOwnedExpense_setsDeltedAt`

**Given** an authenticated user who owns expense `xyz-456`
**When** `DELETE /api/expenses/xyz-456`
**Then** `204 No Content`
**And** `expense.deletedAt` is set (soft delete)
**And** `expenseRepository.save(expense)` called with non-null `deletedAt`
**And** `GET /api/expenses` no longer includes this expense

---

## Scenario 8: Validation errors

**Test name:** `create_withNegativeAmountAndBlankCategory_returns400WithFieldErrors`

**When** `POST /api/expenses` with `{ "amount": 0, "category": "", "date": null }`
**Then** `400 Bad Request`
**And** field errors present for `amount`, `category`, and `date`
**And** `ExpenseFactory` is never called
**And** nothing is persisted

---

## Scenario 9: Access control — wrong owner

**Test name:** `delete_whenCallerIsNotOwner_throwsAccessDeniedException`

**Given** user A owns expense `xyz-456`
**When** user B calls `DELETE /api/expenses/xyz-456`
**Then** service throws `AccessDeniedException`
**And** controller returns `403 Forbidden`
**And** `expense.deletedAt` remains null

**Service unit test:**
```java
var expense = Expense.builder().user(otherUser).build();
when(expenseRepository.findById(expense.getId())).thenReturn(Optional.of(expense));
assertThatThrownBy(() -> expenseService.delete(expense.getId(), "testuser"))
    .isInstanceOf(AccessDeniedException.class);
verify(expenseRepository, never()).save(any());
```
