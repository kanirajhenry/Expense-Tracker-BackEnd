## ADDED Requirements

### Requirement: Authenticated user can create a budget
The system SHALL create a new budget linked to the authenticated user. `spent` SHALL be `0` and `remaining` SHALL equal `limit` on creation. Entity construction SHALL go through `BudgetFactory`.

#### Scenario: Valid request creates budget with zero spent
- **WHEN** `POST /api/budgets` is called with `{ "name": "Groceries", "limit": 500.00 }` and a valid JWT
- **THEN** `201 Created` is returned
- **THEN** response `data` contains `id`, `name`, `limit: 500.00`, `spent: 0`, `remaining: 500.00`, `createdAt`, `updatedAt`
- **THEN** `BudgetFactory.create(request, user)` is called exactly once

#### Scenario: Blank name returns 400 with field error
- **WHEN** `POST /api/budgets` is called with `{ "name": "", "limit": 500.00 }`
- **THEN** `400 Bad Request` is returned
- **THEN** response contains a field error for `name`
- **THEN** `BudgetFactory` is never called

#### Scenario: Negative limit returns 400 with field error
- **WHEN** `POST /api/budgets` is called with `{ "name": "Groceries", "limit": -100 }`
- **THEN** `400 Bad Request` is returned
- **THEN** response contains a field error for `limit`

#### Scenario: Unauthenticated request is rejected
- **WHEN** `POST /api/budgets` is called without a JWT
- **THEN** `401 Unauthorized` is returned
