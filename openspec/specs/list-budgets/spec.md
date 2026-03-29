## ADDED Requirements

### Requirement: Authenticated user can list their budgets
The system SHALL return all non-deleted budgets belonging to the authenticated user. Budgets owned by other users SHALL NOT be included. Soft-deleted budgets (where `deletedAt IS NOT NULL`) SHALL be excluded.

#### Scenario: User with two budgets receives both
- **WHEN** `GET /api/budgets` is called with a valid JWT for a user who owns 2 budgets
- **THEN** `200 OK` is returned with `data` array containing exactly 2 budget objects
- **THEN** each object contains `id`, `name`, `limit`, `spent`, `remaining`, `createdAt`, `updatedAt`

#### Scenario: Other users' budgets are excluded
- **WHEN** `GET /api/budgets` is called by user A
- **THEN** budgets owned by user B are not present in the response

#### Scenario: Soft-deleted budgets are excluded
- **WHEN** a budget has `deletedAt` set and `GET /api/budgets` is called
- **THEN** that budget does not appear in the response array

#### Scenario: Unauthenticated request is rejected
- **WHEN** `GET /api/budgets` is called without a JWT
- **THEN** `401 Unauthorized` is returned
