# Feature: Manage User Budgets

Maps to iOS **BudgetModule**.

## SOLID + TDD Notes

- `BudgetService` is an **interface** — controller depends on the abstraction (D)
- `BudgetServiceImpl` has **one reason to change**: budget business rules (S)
- `BudgetFactory` owns entity construction; mapper owns DTO transformation (S)
- New budget behaviours added via subclass/strategy, not by editing `BudgetServiceImpl` (O)
- Tests drive the design — write `BudgetServiceTest` before `BudgetServiceImpl`

## TDD Order for This Module

```
1. Write BudgetService interface (all method signatures from scenarios below)
2. Write BudgetServiceTest — one test per scenario — all RED
3. Implement BudgetServiceImpl — GREEN
4. Extract BudgetFactory, BudgetMapper — REFACTOR
5. Write BudgetControllerTest — RED
6. Implement BudgetController — GREEN
7. Write BudgetRepositoryTest (custom queries) — RED → GREEN
8. ./mvnw test — full suite green
```

## Data Model

| Field       | Type          | Notes                        |
|-------------|---------------|------------------------------|
| id          | UUID          | Auto-generated               |
| name        | String        | 1–100 chars, required        |
| limit       | BigDecimal    | > 0, required                |
| spent       | BigDecimal    | Computed from active expenses|
| remaining   | BigDecimal    | Computed: limit - spent      |
| createdAt   | LocalDateTime | Auto-set on create           |
| updatedAt   | LocalDateTime | Auto-set on update           |

---

## Scenario 1: List budgets

**Test name:** `findAll_withTwoBudgets_returnsOnlyUserBudgets`

**Given** an authenticated user with 2 budgets (and a 3rd budget belonging to another user)
**When** `GET /api/budgets`
**Then** `200 OK` with array of 2 budget objects
**And** each object contains `id`, `name`, `limit`, `spent`, `remaining`, `createdAt`, `updatedAt`
**And** the other user's budget is not included
**And** soft-deleted budgets are excluded

**Service unit test:**
```java
when(budgetRepository.findByUserAndDeletedAtIsNull(testUser)).thenReturn(List.of(b1, b2));
List<BudgetResponse> result = budgetService.findAll("testuser");
assertThat(result).hasSize(2);
```

---

## Scenario 2: Create budget

**Test name:** `create_withValidRequest_returnsBudgetWithZeroSpent`

**Given** an authenticated user
**When** `POST /api/budgets` with `{ "name": "Groceries", "limit": 500.00 }`
**Then** `201 Created` with the created budget
**And** `spent` is `0`, `remaining` is `500.00`
**And** `BudgetFactory.create(request, user)` is called exactly once
**And** budget is saved linked to the current user

**Controller test:**
```java
mockMvc.perform(post("/api/budgets").header("Authorization", "Bearer " + token)...)
    .andExpect(status().isCreated())
    .andExpect(jsonPath("$.data.spent").value(0))
    .andExpect(jsonPath("$.data.remaining").value(500.00));
```

---

## Scenario 3: Get budget by ID

**Test name:** `findById_withOwnedBudget_returnsCorrectSpent`

**Given** an authenticated user who owns budget `abc-123` with 2 expenses totalling $80
**When** `GET /api/budgets/abc-123`
**Then** `200 OK` with budget details
**And** `spent` reflects sum of non-deleted expenses

---

## Scenario 4: Update budget

**Test name:** `update_withValidRequest_refreshesUpdatedAt`

**Given** an authenticated user who owns budget `abc-123`
**When** `PUT /api/budgets/abc-123` with `{ "name": "Food & Groceries", "limit": 600.00 }`
**Then** `200 OK` with updated name and limit
**And** `updatedAt` is after original `updatedAt`

---

## Scenario 5: Delete budget

**Test name:** `delete_withOwnedBudget_setsDeletdAt`

**Given** an authenticated user who owns budget `abc-123`
**When** `DELETE /api/budgets/abc-123`
**Then** `204 No Content`
**And** `budget.deletedAt` is set (soft delete — never `DELETE FROM`)
**And** `budgetRepository.save(budget)` is called with non-null `deletedAt`
**And** subsequent `GET /api/budgets` excludes this budget

---

## Scenario 6: Get budget with summary

**Test name:** `getSummary_withThreeExpenses_computesPercentUsed`

**Given** an authenticated user who owns budget `abc-123` (limit $500) with expenses totalling $120
**When** `GET /api/budgets/abc-123/summary`
**Then** `200 OK` with:
```json
{
  "spent": 120.00,
  "remaining": 380.00,
  "percentUsed": 24.0,
  "categoryBreakdown": [{ "category": "Food", "amount": 120.00 }]
}
```

---

## Scenario 7: Access control — wrong owner

**Test name:** `findById_whenCallerIsNotOwner_throwsAccessDeniedException`

**Given** user A owns budget `abc-123`
**When** user B calls `GET /api/budgets/abc-123`
**Then** service throws `AccessDeniedException`
**And** controller returns `403 Forbidden`
**And** no budget data is leaked

**Service unit test:**
```java
assertThatThrownBy(() -> budgetService.findById(budget.getId(), "userB"))
    .isInstanceOf(AccessDeniedException.class);
```

---

## Scenario 8: Validation errors

**Test name:** `create_withBlankNameAndNegativeLimit_returns400WithFieldErrors`

**When** `POST /api/budgets` with `{ "name": "", "limit": -100 }`
**Then** `400 Bad Request`
**And** error body contains field errors for both `name` and `limit`
**And** `BudgetFactory` is never called

---

## Scenario 9: Budget not found

**Test name:** `findById_whenBudgetNotFound_throwsResourceNotFoundException`

**When** `GET /api/budgets/{unknownId}`
**Then** service throws `ResourceNotFoundException`
**And** controller returns `404 Not Found` with message containing the ID
