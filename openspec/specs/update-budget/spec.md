## ADDED Requirements

### Requirement: Authenticated user can update their budget
The system SHALL allow the budget owner to update `name` and `limit`. `updatedAt` SHALL be refreshed on save. `spent` and `remaining` SHALL be recomputed from expenses at response time.

#### Scenario: Owner updates name and limit successfully
- **WHEN** `PUT /api/budgets/{id}` is called by the owner with `{ "name": "Food & Groceries", "limit": 600.00 }`
- **THEN** `200 OK` is returned
- **THEN** `data.name` equals `"Food & Groceries"`
- **THEN** `data.limit` equals `600.00`
- **THEN** `data.updatedAt` is after the original `updatedAt`

#### Scenario: Blank name returns 400
- **WHEN** `PUT /api/budgets/{id}` is called with `{ "name": "", "limit": 600.00 }`
- **THEN** `400 Bad Request` is returned with a field error for `name`

#### Scenario: Budget not found returns 404
- **WHEN** `PUT /api/budgets/{unknownId}` is called
- **THEN** `404 Not Found` is returned

#### Scenario: Unauthenticated request is rejected
- **WHEN** `PUT /api/budgets/{id}` is called without a JWT
- **THEN** `401 Unauthorized` is returned
