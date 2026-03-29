## Context

Auth module is complete with `BaseEntity` (UUID id, createdAt, updatedAt, deletedAt), `ApiResponse<T>` envelope, `GlobalExceptionHandler`, and JWT security infrastructure. Budget is the first domain resource — the foundation every other module depends on. Expenses reference budgets via foreign key; Summary reads budget data via `BudgetReader`.

## Goals / Non-Goals

**Goals:**
- Implement full CRUD for budgets scoped to the authenticated user
- Enforce ownership on every operation (read, write, delete)
- Soft-delete only — no hard deletes anywhere
- Expose `BudgetReader` as a narrow interface so downstream modules (Summary, AddExpense) never take a write dependency
- Compute `spent` and `remaining` dynamically from linked expenses (zero-cost at budget creation)
- Follow TDD order: service tests → service impl → controller tests → controller → repository tests

**Non-Goals:**
- Expense creation or linking (Expense module, next)
- Spending alerts or trend analysis (Summary module)
- Budget categories or tags (not in scope)
- Pagination (list returns all user budgets; volume is small per user)

## Decisions

### Decision 1: Interface Segregation — `BudgetReader` + `BudgetWriter`

`BudgetService extends BudgetReader, BudgetWriter`. `SummaryServiceImpl` and `AddExpenseService` will depend only on `BudgetReader` — they never need write access.

**Rationale**: Interface Segregation Principle (I). Prevents accidental coupling of read-only consumers to mutation operations.

**Alternative considered**: Single fat `BudgetService` interface. Rejected — violates ISP and makes mocking in downstream tests heavier than needed.

---

### Decision 2: `spent` is computed from `ExpenseRepository`, not stored on `Budget`

`BudgetServiceImpl.findById()` and `findAll()` will call `expenseRepository.sumByBudgetAndDeletedAtIsNull(budget)` to compute `spent` at query time. `Budget` entity has no `spent` column.

**Rationale**: Avoids denormalisation. No double-write bug where expense create/delete forgets to update budget. Summaries are always accurate.

**Alternative considered**: Store `spent` as a column on `Budget`, updated transactionally when expenses are added. Rejected — adds complexity and risk of inconsistency; volume per budget is small enough that a sum query is negligible.

---

### Decision 3: `BudgetFactory` owns entity construction

`BudgetServiceImpl` never calls `new Budget(...)`. All construction goes through `BudgetFactory.create(BudgetRequest, User)`.

**Rationale**: Factory pattern keeps entity construction testable in isolation. When entity shape changes (new field), only `BudgetFactory` and its test change — not every service method.

---

### Decision 4: `BudgetMapper` is a plain Spring `@Component`, not MapStruct

A hand-written mapper `BudgetMapper.toResponse(Budget, BigDecimal spent)` gives explicit control over computed fields (`spent`, `remaining`). MapStruct cannot compute `remaining = limit - spent` without custom code anyway.

**Alternative considered**: MapStruct. Rejected — computed fields require the same custom logic, with added dependency and annotation-processing complexity.

---

### Decision 5: Ownership check in service, not controller

Every `BudgetServiceImpl` method that takes an `id` fetches the budget, then asserts `budget.getUser().getUsername().equals(username)`. Throws `AccessDeniedException` on mismatch.

**Rationale**: Controller is HTTP-only. Business rules (including access control on domain objects) live in the service. This keeps the controller thin and makes the ownership rule unit-testable without MockMvc.

---

### Decision 6: `@Transactional` on service, read-only hint on reads

`BudgetServiceImpl` is `@Transactional`. `findAll` and `findById` use `@Transactional(readOnly = true)` for a slight Hibernate optimisation (no dirty-checking overhead).

## Risks / Trade-offs

- **`spent` computed at query time**: If a user has thousands of expenses per budget, the sum query adds latency. Mitigation: acceptable for personal finance scale; can add caching later.
- **No pagination**: `findAll` returns all budgets for a user. Acceptable assumption — personal finance users rarely exceed 20–30 budgets. Mitigation: trivial to add `Pageable` to `BudgetRepository` later without breaking the service interface contract.
- **Soft delete + expense orphans**: When a budget is soft-deleted, its expenses are not automatically soft-deleted. They remain queryable by expense ID. Mitigation: defined behaviour — soft-deleted budget simply disappears from list; expense module will handle its own filtering. Document clearly.
