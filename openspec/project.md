# ExpenseTracker — Architecture Decisions

## Framework & Language

- **Java 25** with **Spring Boot 3.5.13** — virtual threads via Project Loom; structured concurrency ready
- Spring Boot auto-configuration; explicit `@Configuration` only where defaults are insufficient
- **Lombok** reduces boilerplate; `@Builder` everywhere for test readability and Factory pattern support

---

## SOLID Principles — Applied

### S — Single Responsibility
Each class has exactly one reason to change:
- `BudgetController` — only HTTP mapping; changes when API contract changes
- `BudgetServiceImpl` — only business rules; changes when business rules change
- `BudgetFactory` — only entity construction; changes when entity shape changes
- `BudgetMapper` — only DTO transformation; changes when response shape changes
- `JwtTokenProvider` — only JWT encoding/decoding; changes when token format changes

### O — Open/Closed
Extend behaviour via new implementations, not by modifying existing code:
- New alert thresholds → add a new `AlertStrategy` implementation, no changes to `SummaryServiceImpl`
- New summary type → add a new `SummaryStrategy`, no changes to `SummaryController`
- New auth provider → add a new `AuthServiceImpl`, no changes to `AuthController`

### L — Liskov Substitution
Every concrete implementation is a true substitute for its interface:
- `BudgetServiceImpl` satisfies `BudgetService` contract fully
- Test doubles (`FakeBudgetRepository`, `MockBudgetService`) swap in without test modification
- All `AlertStrategy` implementations produce the same-shaped `AlertResponse`

### I — Interface Segregation
Narrow interfaces over fat ones:
```java
interface BudgetReader  { List<BudgetResponse> findAll(String username); BudgetResponse findById(UUID id, String username); }
interface BudgetWriter  { BudgetResponse create(BudgetRequest req, String username); BudgetResponse update(UUID id, BudgetRequest req, String username); void delete(UUID id, String username); }
interface BudgetService extends BudgetReader, BudgetWriter {}
```
`SummaryServiceImpl` depends only on `BudgetReader` — it never needs write access.

### D — Dependency Inversion
High-level modules depend on abstractions:
```java
// BudgetServiceImpl depends on the interface, not the JPA class
private final BudgetRepository budgetRepository;  // interface
private final AlertStrategy alertStrategy;         // interface

// Spring injects the concrete implementation at runtime
```
This makes unit tests trivially easy — inject Mockito mocks directly.

---

## Design Patterns

### Repository Pattern
Isolates all persistence behind an interface. Business logic never calls JPA directly.
```
BudgetService → BudgetRepository (interface) → Spring Data JPA (impl)
                                             → FakeBudgetRepository (test impl)
```

### Strategy Pattern
Pluggable algorithms for budget alert thresholds:
```java
interface AlertStrategy {
    AlertLevel evaluate(BigDecimal spent, BigDecimal limit);
}
class WarningAlertStrategy implements AlertStrategy { /* >= 80% */ }
class CriticalAlertStrategy implements AlertStrategy { /* >= 100% */ }
```
`SummaryServiceImpl` receives the list of strategies via constructor injection; evaluated in order.

### Factory Pattern
All entity construction goes through a Factory — never `new Entity()` scattered in services:
```java
class BudgetFactory {
    Budget create(BudgetRequest request, User owner) { ... }
}
class ExpenseFactory {
    Expense create(ExpenseRequest request, User owner, Budget budget) { ... }
}
```
Factories are pure functions — easy to unit test without Spring context.

### Builder Pattern (Lombok `@Builder`)
All DTOs and entities use `@Builder` — readable test setup and fluent construction:
```java
var budget = Budget.builder().name("Groceries").limitAmount(new BigDecimal("500")).user(user).build();
var request = BudgetRequest.builder().name("Groceries").limit(new BigDecimal("500")).build();
```

### Facade Pattern
`AddExpenseService` is a Facade: single entry point that coordinates validate + create + budget update:
```java
interface AddExpenseService {
    ExpenseValidateResponse validate(ExpenseValidateRequest request, String username);
    ExpenseResponse addFromForm(ExpenseRequest request, String username);
}
```
The iOS `AddExpenseView` calls one service, not three.

### Observer / Event Pattern
`BudgetEventPublisher` fires Spring `ApplicationEvent` when a budget threshold is crossed:
```java
class BudgetThresholdEvent extends ApplicationEvent { ... }
// SummaryService listens; could notify iOS via push or flag in next summary response
```
Decouples the "budget updated" write path from the "alert generated" read path.

### Template Method Pattern
`BaseSummaryCalculator` defines the calculation skeleton; subclasses fill in date-filtering:
```java
abstract class BaseSummaryCalculator {
    final SummaryResponse calculate(String username) {
        List<Expense> expenses = fetchExpenses(username);   // hook
        return aggregate(expenses);                         // shared
    }
    abstract List<Expense> fetchExpenses(String username);
}
```

---

## TDD — Test-Driven Development

### The Rule
**No production code without a failing test.** Every class is driven by its test first.

### Red → Green → Refactor Cycle

```
1. RED   — write the smallest test that describes one behaviour, run it, watch it FAIL
2. GREEN — write the minimum production code to make it pass, nothing more
3. REFACTOR — improve structure (extract Factory, rename, simplify) — tests stay GREEN
```

### Test Pyramid

```
         /\
        /  \  E2E (few — full HTTP round-trips)
       /----\
      / Integ \ Integration (@SpringBootTest + MockMvc)
     /----------\
    /    Unit    \ Unit (many — Mockito, pure Java, fast)
   /--------------\
```

- **Unit tests** — test one class; mock all dependencies; run in milliseconds
- **Integration tests** — test HTTP layer end-to-end with real Spring context; `@Transactional` rollback
- **Repository tests** — `@DataJpaTest` with H2; test custom queries only

### Test Naming Convention
```
methodName_stateUnderTest_expectedBehaviour
```
Examples:
```java
findAll_withTwoBudgets_returnsOnlyUserBudgets()
create_withValidRequest_returnsBudgetWithZeroSpent()
delete_whenCallerIsNotOwner_throwsAccessDeniedException()
findById_whenBudgetNotFound_throwsResourceNotFoundException()
```

### Test Structure: Arrange / Act / Assert
```java
@Test
void create_withValidRequest_returnsBudgetWithZeroSpent() {
    // Arrange
    var request = BudgetRequest.builder().name("Groceries").limit(new BigDecimal("500")).build();
    var savedBudget = Budget.builder().id(UUID.randomUUID()).name("Groceries")
            .limitAmount(new BigDecimal("500")).user(testUser).build();
    when(budgetRepository.save(any())).thenReturn(savedBudget);

    // Act
    BudgetResponse result = budgetService.create(request, testUser.getUsername());

    // Assert
    assertThat(result.getName()).isEqualTo("Groceries");
    assertThat(result.getSpent()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(result.getRemaining()).isEqualByComparingTo(new BigDecimal("500"));
}
```

### What to Test at Each Layer

| Layer | Tool | What to assert |
|-------|------|----------------|
| Service (unit) | Mockito | business rules, ownership checks, exceptions thrown, DTO shape |
| Controller (integration) | MockMvc | HTTP status codes, JSON response structure, auth required |
| Repository | @DataJpaTest | custom JPQL/derived queries only; skip trivial save/findById |
| Factory (unit) | plain JUnit | entity constructed correctly from DTO |
| Strategy (unit) | plain JUnit | alert level returned for boundary values |

### Coverage Target

- Service layer: **90%** line coverage (business logic lives here)
- Controller layer: **80%** (happy path + auth failure + validation failure)
- Repository: **70%** (custom queries only)

---

## API Design

- RESTful resource URLs; plural nouns; no verbs in paths (except `/validate`)
- `ApiResponse<T>` envelope: `{ success, message, data }`
- Errors: `{ success: false, message, errors: [{ field, message }] }`
- JWT Bearer required on all `/api/**` except `/api/auth/**`
- SpringDoc generates OpenAPI at `/swagger-ui.html`

---

## Database Layer

- MySQL 8; `ddl-auto=update` in dev; Flyway migrations for prod
- `BaseEntity`: `id (UUID)`, `createdAt`, `updatedAt`, `deletedAt`
- Soft delete everywhere: `deletedAt IS NULL` filter in all queries
- Repository tests use H2 in-memory (`@DataJpaTest`)

---

## Security

- Stateless JWT; `JwtAuthFilter` validates on every request
- BCrypt strength 12 for passwords
- Resource-level ownership check in every service method; throws `AccessDeniedException`

---

## Error Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`):
- `ResourceNotFoundException` → 404
- `MethodArgumentNotValidException` → 400 + field errors
- `AccessDeniedException` → 403
- `AuthenticationException` → 401
- `Exception` → 500

---

## Logging

- SLF4J + Logback; `INFO` prod / `DEBUG` dev
- MDC carries `requestId` and `userId`
- Never log PII, passwords, or tokens

---

## Module Development Cycle (TDD + SOLID)

For each module:

```
1. Read spec in openspec/specs/<name>/spec.md
2. Define Service interface (I, D)
3. Write ALL unit tests for ServiceImpl (RED)
4. Implement ServiceImpl (GREEN)
5. Refactor — extract Factory, clean Mapper (REFACTOR)
6. Write ALL controller integration tests (RED)
7. Implement Controller (GREEN)
8. Write Repository tests for custom queries (RED → GREEN)
9. ./mvnw test — full suite GREEN
10. /opsx:verify → /opsx:archive
```
