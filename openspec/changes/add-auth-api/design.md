## Context

The project has `spring-boot-starter-security` and `jjwt-api/impl/jackson 0.12.3` already declared in `pom.xml`. Spring Security auto-configuration is active, which by default locks all endpoints with HTTP Basic. We need to replace this with a stateless JWT flow and wire a `OncePerRequestFilter` to validate Bearer tokens on every request.

All future modules (`BudgetController`, `ExpenseController`, `SummaryController`) depend on `@AuthenticationPrincipal UserDetails` resolving to the authenticated user. This change must be complete — and its integration tests green — before any other module begins.

Package: `com.kani.expense_tracker.auth`

## Goals / Non-Goals

**Goals:**
- `POST /api/auth/register` — create account, return JWT
- `POST /api/auth/login` — validate credentials, return JWT
- JWT HS256 signed with configurable secret + expiry from `application.properties`
- `JwtAuthFilter` extracts Bearer token, sets `SecurityContextHolder` on every request
- `SecurityConfig` permits `/api/auth/**` and `/swagger-ui/**`; locks everything else
- BCrypt password hashing (strength 12)
- TDD: `AuthServiceTest` (unit) written first; `AuthControllerTest` (integration) written before `AuthController`
- SOLID: `AuthService` is an interface; `AuthController` depends on the abstraction

**Non-Goals:**
- Refresh tokens — out of scope; token lifetime is sufficient for iOS dev cycle
- OAuth2 / social login
- Email verification or password reset
- Role-based access control (all authenticated users are equal for now)
- Rate limiting on auth endpoints

## Decisions

### D1: HS256 JWT via jjwt 0.12.3 (not Spring Security OAuth2)

**Chosen:** `io.jsonwebtoken` (`Jwts.builder()` / `Jwts.parser()`) — already in `pom.xml`, simple, no extra server infrastructure.

**Alternatives considered:**
- Spring Security OAuth2 Resource Server — needs `spring-security-oauth2-resource-server`; overkill for a single-tenant mobile backend
- Opaque tokens stored in DB — adds state; stateless JWT is simpler and fits iOS token storage model

### D2: Stateless sessions (`SessionCreationPolicy.STATELESS`)

No `HttpSession` is created. Each request is independently authenticated via the JWT. This is correct for a REST API consumed by iOS.

### D3: `AuthService` interface + `AuthServiceImpl`

Follows Dependency Inversion. `AuthController` depends on `AuthService` (interface). `AuthServiceImpl` is the only implementation. Mocking `AuthService` in `AuthControllerTest` is trivial — no Spring context needed for the happy-path controller unit test.

### D4: `UserDetailsServiceImpl` as a separate `@Service`

Spring Security's `DaoAuthenticationProvider` requires a `UserDetailsService` bean. Separating it from `AuthServiceImpl` keeps `AuthServiceImpl` focused on registration/login business logic (Single Responsibility). `UserDetailsServiceImpl` has one job: load `User` by username from `UserRepository`.

### D5: TDD order (enforced by this design)

```
1. JwtTokenProviderTest (unit) — RED → GREEN
2. AuthServiceTest (unit, Mockito) — RED → GREEN
3. AuthControllerTest (integration, MockMvc) — RED → GREEN
4. Implement AuthController — GREEN
5. ./mvnw test — full suite green
```

No production code is written until its test is failing.

## Risks / Trade-offs

**[Risk] JWT secret in application.properties** → In dev this is fine. In prod the secret MUST come from an env var or secret manager. Mitigation: document in `application.properties` that the default value must be overridden.

**[Risk] No token revocation** → A stolen token is valid until expiry. Mitigation: keep expiry short (24h default); acceptable for a mobile dev backend.

**[Risk] BCrypt strength 12 adds ~300ms to login** → Acceptable for a login endpoint; not on the hot path. Mitigation: strength is configurable via `@Value` if needed.

**[Risk] Username collisions on register** → Mitigation: `UserRepository.existsByUsername()` check in `AuthServiceImpl`; returns 409 Conflict on duplicate.

## Migration Plan

1. Add `application.properties` keys: `jwt.secret` (base64 256-bit) and `jwt.expiration=86400000`
2. Run `./mvnw test` — all auth tests green
3. Start app with `./mvnw spring-boot:run`
4. Smoke test: `POST /api/auth/register` → get token → `GET /api/budgets` with `Authorization: Bearer <token>` → 200 (empty list once Budget module exists)

Rollback: remove `SecurityConfig`, revert to Spring Security defaults.

## Open Questions

(none — scope is fully defined)
