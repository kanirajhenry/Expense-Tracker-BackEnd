## ADDED Requirements

### Requirement: Authenticated user can soft-delete their budget
The system SHALL soft-delete a budget by setting `deletedAt` to the current timestamp. No `DELETE FROM` SQL SHALL ever be executed. Soft-deleted budgets SHALL be excluded from all list and get operations.

#### Scenario: Owner soft-deletes a budget
- **WHEN** `DELETE /api/budgets/{id}` is called by the budget owner
- **THEN** `204 No Content` is returned
- **THEN** `budget.deletedAt` is set to a non-null timestamp
- **THEN** `budgetRepository.save(budget)` is called (not delete)

#### Scenario: Deleted budget excluded from list
- **WHEN** a budget is soft-deleted and `GET /api/budgets` is called
- **THEN** the soft-deleted budget is not present in the response

#### Scenario: Budget not found returns 404
- **WHEN** `DELETE /api/budgets/{unknownId}` is called
- **THEN** `404 Not Found` is returned

#### Scenario: Unauthenticated request is rejected
- **WHEN** `DELETE /api/budgets/{id}` is called without a JWT
- **THEN** `401 Unauthorized` is returned
