## 1. DTOs

- [x] 1.1 Create `BudgetRequest.java` with `name` (NotBlank, max 100) and `limit` (NotNull, Positive) fields, `@Builder`
- [x] 1.2 Create `BudgetResponse.java` with `id`, `name`, `limit`, `spent`, `remaining`, `createdAt`, `updatedAt`, `@Builder`
- [x] 1.3 Create `BudgetSummaryResponse.java` with `spent`, `remaining`, `percentUsed`, `categoryBreakdown` list, `@Builder`
- [x] 1.4 Create `CategoryBreakdown.java` (nested DTO) with `category` and `amount` fields, `@Builder`

## 2. Entity & Repository

- [x] 2.1 Create `Budget.java` entity extending `BaseEntity` with `name`, `limitAmount`, `user` (`@ManyToOne`), `@Table(name = "budgets")`
- [x] 2.2 Create `BudgetRepository.java` extending `JpaRepository<Budget, UUID>` with `findByUserAndDeletedAtIsNull(User user)` query method

## 3. Service Interface

- [x] 3.1 Create `BudgetReader.java` interface with `findAll(String username)` and `findById(UUID id, String username)` returning DTOs
- [x] 3.2 Create `BudgetWriter.java` interface with `create`, `update`, `delete`, `getSummary` method signatures
- [x] 3.3 Create `BudgetService.java` interface extending `BudgetReader` and `BudgetWriter`

## 4. Service Unit Tests (RED)

- [x] 4.1 Create `BudgetServiceTest.java` — write `findAll_withTwoBudgets_returnsOnlyUserBudgets` test (RED)
- [x] 4.2 Write `create_withValidRequest_returnsBudgetWithZeroSpent` test (RED)
- [x] 4.3 Write `findById_withOwnedBudget_returnsCorrectSpent` test (RED)
- [x] 4.4 Write `update_withValidRequest_refreshesUpdatedAt` test (RED)
- [x] 4.5 Write `delete_withOwnedBudget_setsDeletedAt` test (RED)
- [x] 4.6 Write `getSummary_withThreeExpenses_computesPercentUsed` test (RED)
- [x] 4.7 Write `findById_whenCallerIsNotOwner_throwsAccessDeniedException` test (RED)
- [x] 4.8 Write `findById_whenBudgetNotFound_throwsResourceNotFoundException` test (RED)
- [x] 4.9 Write `create_withBlankNameAndNegativeLimit_validation` test (RED)
- [x] 4.10 Run tests — confirm all RED

## 5. Factory & Mapper

- [x] 5.1 Create `BudgetFactory.java` — `create(BudgetRequest request, User user)` returning `Budget` entity
- [x] 5.2 Create `BudgetFactoryTest.java` — verify entity fields mapped correctly from request
- [x] 5.3 Create `BudgetMapper.java` — `toResponse(Budget budget, BigDecimal spent)` computing `remaining`
- [x] 5.4 Create `CategoryBreakdownMapper` logic inside `BudgetMapper` — groups expenses by category

## 6. Service Implementation (GREEN)

- [x] 6.1 Create `BudgetServiceImpl.java` — implement `findAll` using `budgetRepository.findByUserAndDeletedAtIsNull`
- [x] 6.2 Implement `findById` — fetch, ownership check (`AccessDeniedException`), compute spent via expense sum
- [x] 6.3 Implement `create` — use `BudgetFactory`, save, return `BudgetMapper.toResponse` with spent=0
- [x] 6.4 Implement `update` — fetch, ownership check, update name+limit, save, return mapped response
- [x] 6.5 Implement `delete` — fetch, ownership check, set `deletedAt`, save (no hard delete)
- [x] 6.6 Implement `getSummary` — fetch, ownership check, compute spent + categoryBreakdown + percentUsed
- [x] 6.7 Run `BudgetServiceTest` — confirm all GREEN

## 7. Controller Integration Tests (RED)

- [x] 7.1 Create `BudgetControllerTest.java` — write `GET /api/budgets` returns 200 with 2 budgets test (RED)
- [x] 7.2 Write `POST /api/budgets` returns 201 with spent=0 test (RED)
- [x] 7.3 Write `GET /api/budgets/{id}` returns 200 test (RED)
- [x] 7.4 Write `PUT /api/budgets/{id}` returns 200 with updated name test (RED)
- [x] 7.5 Write `DELETE /api/budgets/{id}` returns 204 test (RED)
- [x] 7.6 Write `GET /api/budgets/{id}/summary` returns 200 with percentUsed test (RED)
- [x] 7.7 Write unauthenticated request returns 401 test (RED)
- [x] 7.8 Write non-owner returns 403 test (RED)
- [x] 7.9 Write `POST /api/budgets` blank name returns 400 with field errors test (RED)
- [x] 7.10 Run tests — confirm all RED

## 8. Controller Implementation (GREEN)

- [x] 8.1 Create `BudgetController.java` with `@RestController`, `@RequestMapping("/api/budgets")`, inject `BudgetService`
- [x] 8.2 Implement `GET /api/budgets` — extract username from `Authentication`, delegate to `budgetService.findAll`
- [x] 8.3 Implement `POST /api/budgets` — `@Valid @RequestBody BudgetRequest`, delegate to `create`, return 201
- [x] 8.4 Implement `GET /api/budgets/{id}` — delegate to `findById`
- [x] 8.5 Implement `PUT /api/budgets/{id}` — delegate to `update`
- [x] 8.6 Implement `DELETE /api/budgets/{id}` — delegate to `delete`, return 204
- [x] 8.7 Implement `GET /api/budgets/{id}/summary` — delegate to `getSummary`
- [x] 8.8 Run `BudgetControllerTest` — confirm all GREEN

## 9. Repository Tests

- [x] 9.1 Create `BudgetRepositoryTest.java` with `@DataJpaTest`
- [x] 9.2 Write `findByUserAndDeletedAtIsNull_excludesSoftDeleted` test — confirm soft-deleted budget not returned
- [x] 9.3 Write `findByUserAndDeletedAtIsNull_excludesOtherUsersBudgets` test
- [x] 9.4 Run `BudgetRepositoryTest` — confirm GREEN

## 10. Full Suite Verification

- [x] 10.1 Run `./mvnw test` — full test suite GREEN (auth + budget)
- [x] 10.2 Run `./mvnw spring-boot:run` and verify Swagger at `/swagger-ui.html` shows `/api/budgets` endpoints
- [x] 10.3 Run `/opsx:verify` — confirm all specs covered
