## ADDED Requirements

### Requirement: Budget operations are restricted to the resource owner
The system SHALL enforce ownership on every budget operation. Any attempt by a non-owner to read, update, or delete a budget SHALL result in `AccessDeniedException` thrown at the service layer, which the `GlobalExceptionHandler` maps to `403 Forbidden`. No budget data SHALL be leaked in the error response.

#### Scenario: Non-owner GET returns 403
- **WHEN** user B calls `GET /api/budgets/{id}` for a budget owned by user A
- **THEN** `AccessDeniedException` is thrown in `BudgetServiceImpl`
- **THEN** `403 Forbidden` is returned
- **THEN** no budget data is present in the response body

#### Scenario: Non-owner PUT returns 403
- **WHEN** user B calls `PUT /api/budgets/{id}` for a budget owned by user A
- **THEN** `403 Forbidden` is returned

#### Scenario: Non-owner DELETE returns 403
- **WHEN** user B calls `DELETE /api/budgets/{id}` for a budget owned by user A
- **THEN** `403 Forbidden` is returned

#### Scenario: Non-owner GET summary returns 403
- **WHEN** user B calls `GET /api/budgets/{id}/summary` for a budget owned by user A
- **THEN** `403 Forbidden` is returned
