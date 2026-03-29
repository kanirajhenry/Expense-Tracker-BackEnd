## ADDED Requirements

### Requirement: Authenticated user can retrieve a budget spending summary
The system SHALL return a summary for a single budget including `spent`, `remaining`, `percentUsed`, and a `categoryBreakdown` array. All values SHALL be computed from non-deleted expenses at query time.

#### Scenario: Budget with expenses returns correct percentUsed
- **WHEN** `GET /api/budgets/{id}/summary` is called for a budget with `limit: 500.00` and expenses totalling `120.00`
- **THEN** `200 OK` is returned
- **THEN** `data.spent` equals `120.00`
- **THEN** `data.remaining` equals `380.00`
- **THEN** `data.percentUsed` equals `24.0`

#### Scenario: Category breakdown groups expenses correctly
- **WHEN** a budget has expenses in categories `Food` ($80) and `Transport` ($40)
- **THEN** `data.categoryBreakdown` contains two entries: `{ "category": "Food", "amount": 80.00 }` and `{ "category": "Transport", "amount": 40.00 }`

#### Scenario: Budget with no expenses returns zero summary
- **WHEN** `GET /api/budgets/{id}/summary` is called for a budget with no expenses
- **THEN** `data.spent` equals `0`
- **THEN** `data.remaining` equals the full `limit`
- **THEN** `data.percentUsed` equals `0.0`
- **THEN** `data.categoryBreakdown` is an empty array

#### Scenario: Budget not found returns 404
- **WHEN** `GET /api/budgets/{unknownId}/summary` is called
- **THEN** `404 Not Found` is returned
