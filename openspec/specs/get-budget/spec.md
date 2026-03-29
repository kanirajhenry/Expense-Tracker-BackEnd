## ADDED Requirements

### Requirement: Authenticated user can retrieve a budget by ID
The system SHALL return a single budget by ID. `spent` SHALL reflect the sum of all non-deleted expenses linked to that budget. `remaining` SHALL be computed as `limit - spent`.

#### Scenario: Owner retrieves budget with correct spent amount
- **WHEN** `GET /api/budgets/{id}` is called by the budget owner and the budget has expenses totalling $80
- **THEN** `200 OK` is returned
- **THEN** `data.spent` equals `80.00`
- **THEN** `data.remaining` equals `limit - 80.00`

#### Scenario: Budget not found returns 404
- **WHEN** `GET /api/budgets/{unknownId}` is called
- **THEN** `404 Not Found` is returned
- **THEN** response message contains the unknown ID

#### Scenario: Unauthenticated request is rejected
- **WHEN** `GET /api/budgets/{id}` is called without a JWT
- **THEN** `401 Unauthorized` is returned
