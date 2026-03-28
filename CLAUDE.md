# ExpenseTracker — Spring Boot Backend

## Tech Stack

| Layer      | Technology                          |
|------------|-------------------------------------|
| Language   | Java 25                             |
| Framework  | Spring Boot 3.5.13                  |
| Database   | MySQL                               |
| ORM        | Spring Data JPA (Hibernate)         |
| Security   | Spring Security + JWT (jjwt 0.12.3) |
| Docs       | SpringDoc OpenAPI 2.8.16            |
| Boilerplate| Lombok                              |
| Build      | Maven                               |
| Testing    | JUnit 5, Mockito, MockMvc, @DataJpaTest |

---

## Development Philosophy

### TDD — Test First, Always

Every feature follows Red → Green → Refactor:

1. **Red** — write a failing test that describes the behaviour
2. **Green** — write the minimum code to make it pass
3. **Refactor** — clean up without breaking the tests

```
Write failing test → Run (RED) → Implement → Run (GREEN) → Refactor → Run (still GREEN)
```

Never write production code without a failing test driving it.

### SOLID Principles

| Principle | How it applies here |
|-----------|---------------------|
| **S** Single Responsibility | One class, one reason to change. `BudgetService` only handles budget business logic — not HTTP, not persistence directly |
| **O** Open/Closed | Extend behaviour via new implementations (`AlertStrategy`, `SummaryStrategy`), not by modifying existing classes |
| **L** Liskov Substitution | All `BudgetRepository` implementations are interchangeable; test doubles swap in cleanly |
| **I** Interface Segregation | `BudgetReader` and `BudgetWriter` separate interfaces; Summary consumers only depend on `BudgetReader` |
| **D** Dependency Inversion | Services depend on interfaces (`BudgetRepository`, `AlertStrategy`), not concrete classes |

### Design Patterns in Use

| Pattern | Where |
|---------|-------|
| **Repository** | `BudgetRepository`, `ExpenseRepository` — isolates persistence |
| **Strategy** | `AlertStrategy` — swappable budget alert threshold logic |
| **Factory** | `ExpenseFactory`, `BudgetFactory` — centralised entity construction |
| **Builder** | All entities and DTOs via Lombok `@Builder` |
| **Template Method** | `BaseSummaryService` — skeleton algorithm, subclasses fill steps |
| **Facade** | `AddExpenseService` — single entry point coordinating validation + creation + budget update |
| **Observer** | `BudgetEventPublisher` — notifies listeners when budget threshold crossed |

---

## Architecture

```
Controller (HTTP) → Service (Business Logic) → Repository (Persistence)
                         ↕                            ↕
                    Interfaces                    Entities
                         ↕
                    DTOs (boundary)
                         ↕
                    Mappers / Factories
```

- **Controllers** — HTTP only; no business logic; delegate to Service interfaces
- **Services** — implement `BudgetService` interface; `@Transactional`; return DTOs only
- **Repositories** — interface extending `JpaRepository`; concrete implementation is Spring-generated
- **Entities** — JPA-mapped; never cross the service boundary outward
- **DTOs** — validated at entry; immutable responses
- **Factories** — create entities from DTOs; testable in isolation
- **Strategies** — pluggable algorithms (alert levels, summary calculations)

---

## Directory Structure

```
src/
  main/java/com/kani/expense_tracker/
    common/
      BaseEntity.java              — id, createdAt, updatedAt, deletedAt
      ApiResponse.java             — generic response envelope
      GlobalExceptionHandler.java  — @RestControllerAdvice
      ResourceNotFoundException.java
    auth/
      User.java                    — entity
      UserRepository.java          — interface
      AuthController.java
      AuthService.java             — interface
      AuthServiceImpl.java
      JwtTokenProvider.java
      JwtAuthFilter.java
      SecurityConfig.java
    budget/
      Budget.java                  — entity
      BudgetRepository.java        — interface
      BudgetService.java           — interface (S, I, D)
      BudgetServiceImpl.java       — implementation
      BudgetController.java
      BudgetFactory.java           — Factory pattern
      BudgetMapper.java
      dto/
        BudgetRequest.java
        BudgetResponse.java
        BudgetSummaryResponse.java
    expense/
      Expense.java                 — entity
      ExpenseRepository.java       — interface
      ExpenseService.java          — interface
      ExpenseServiceImpl.java
      ExpenseController.java
      ExpenseFactory.java          — Factory pattern
      ExpenseMapper.java
      dto/
        ExpenseRequest.java
        ExpenseResponse.java
        ExpenseValidateRequest.java
        ExpenseValidateResponse.java
    summary/
      SummaryService.java          — interface
      SummaryServiceImpl.java
      SummaryController.java
      strategy/
        AlertStrategy.java         — interface (Strategy pattern)
        WarningAlertStrategy.java
        CriticalAlertStrategy.java
      dto/
        SummaryResponse.java
        MonthlySummaryResponse.java
        CategorySummaryResponse.java
        TrendResponse.java
        AlertResponse.java
  test/java/com/kani/expense_tracker/
    budget/
      BudgetServiceTest.java       — unit, Mockito
      BudgetControllerTest.java    — integration, MockMvc
      BudgetRepositoryTest.java    — @DataJpaTest
      BudgetFactoryTest.java       — unit
    expense/
      ExpenseServiceTest.java
      ExpenseControllerTest.java
      ExpenseRepositoryTest.java
    summary/
      SummaryServiceTest.java
      AlertStrategyTest.java       — tests Strategy implementations
    auth/
      AuthServiceTest.java
      JwtTokenProviderTest.java
openspec/
  project.md
  specs/
    budget-api/spec.md
    expense-api/spec.md
    summary-api/spec.md
    add-expense-api/spec.md
.claude/
  skills/
    spring-boot-backend/SKILL.md
```

---

## TDD Workflow Per Module

For every new module (e.g. Budget), follow this exact order:

```
1. Write BudgetServiceTest (unit) — all scenarios, all FAIL
2. Write BudgetService interface
3. Implement BudgetServiceImpl — tests go GREEN
4. Write BudgetControllerTest (integration) — all FAIL
5. Implement BudgetController — tests go GREEN
6. Write BudgetRepositoryTest (@DataJpaTest) — all FAIL
7. Confirm repository queries — tests go GREEN
8. Refactor — extract Factory, clean Mapper — tests still GREEN
9. ./mvnw test — full suite green before moving on
```

---

## Running the App

```bash
# Start MySQL
docker run -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=expense_tracker mysql:8

# Run all tests (TDD gate — must pass before run)
./mvnw test

# Run app
./mvnw spring-boot:run

# Build
./mvnw clean package
```

## Key Commands

```bash
# Run only unit tests
./mvnw test -Dgroups=unit

# Run only integration tests
./mvnw test -Dgroups=integration

# Coverage report
./mvnw verify   # generates target/site/jacoco/index.html

# OpenSpec workflow
/opsx:propose   — Propose feature (reads spec + project.md)
/opsx:apply     — Implement (TDD order enforced by skill)
/opsx:verify    — Verify tests exist and pass
/opsx:archive   — Archive once green
```

## iOS Module Alignment

| iOS Module      | Backend API                              |
|-----------------|------------------------------------------|
| BudgetModule    | /api/budgets                             |
| ExpenseModule   | /api/expenses                            |
| SummaryModule   | /api/summary                             |
| AddExpenseView  | /api/expenses/validate + /api/expenses   |

## Configuration

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/expense_tracker
spring.datasource.username=root
spring.datasource.password=root
spring.jpa.hibernate.ddl-auto=update
jwt.secret=<256-bit-base64-secret>
jwt.expiration=86400000
logging.level.com.kani=DEBUG
```
