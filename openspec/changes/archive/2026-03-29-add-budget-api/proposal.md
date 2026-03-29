## Why

The iOS BudgetModule needs a backend API to create, read, update, and delete budgets per user. Without this, the app cannot persist or retrieve any budget data — it is the foundational resource that expenses and summaries depend on.

## What Changes

- New `Budget` JPA entity with soft-delete support via `BaseEntity`
- New `BudgetRepository` interface with user-scoped and soft-delete-aware queries
- New `BudgetService` interface (`BudgetReader` + `BudgetWriter`) and `BudgetServiceImpl`
- New `BudgetFactory` for centralised entity construction (Factory pattern)
- New `BudgetMapper` for entity-to-DTO transformation
- New `BudgetController` exposing RESTful endpoints at `/api/budgets`
- New DTOs: `BudgetRequest`, `BudgetResponse`, `BudgetSummaryResponse`
- Full TDD test suite: `BudgetServiceTest`, `BudgetControllerTest`, `BudgetRepositoryTest`, `BudgetFactoryTest`

## Capabilities

### New Capabilities

- `list-budgets`: Authenticated user retrieves all their non-deleted budgets
- `create-budget`: Authenticated user creates a budget linked to their account
- `get-budget`: Retrieve a single budget by ID with computed spent/remaining fields
- `update-budget`: Modify name and limit of an owned budget
- `delete-budget`: Soft-delete an owned budget (sets `deletedAt`, never `DELETE FROM`)
- `budget-summary`: Get per-budget spending breakdown with `percentUsed` and category breakdown
- `budget-access-control`: Ownership enforced on every operation — wrong owner throws `AccessDeniedException`

### Modified Capabilities

_(none — this is a net-new module with no existing spec changes)_

## Impact

- **New package**: `com.kani.expense_tracker.budget`
- **Database**: New `budgets` table; `User` entity remains unchanged
- **Security**: All `/api/budgets/**` endpoints require JWT Bearer token
- **Dependencies**: No new Maven dependencies — uses existing JPA, Validation, Security, Lombok
- **Downstream**: `Expense` module (to be built next) will reference `Budget` via foreign key; `Summary` module will read from `BudgetRepository` via `BudgetReader` interface
