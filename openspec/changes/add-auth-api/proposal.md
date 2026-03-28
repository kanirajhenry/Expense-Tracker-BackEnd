## Why

Every other API module (Budget, Expense, Summary) requires an authenticated user. Without Auth, no feature can be built or tested end-to-end. Auth is the foundation — it provides JWT issuance, user identity, and the security filter chain that protects all `/api/**` routes.

## What Changes

- New `User` entity and `UserRepository` for persistent user accounts
- New `POST /api/auth/register` endpoint — creates account, returns JWT
- New `POST /api/auth/login` endpoint — validates credentials, returns JWT
- New `JwtTokenProvider` — generates and validates HS256 signed tokens
- New `JwtAuthFilter` — `OncePerRequestFilter` that extracts and validates Bearer token on every request
- New `SecurityConfig` — stateless session, permits `/api/auth/**`, locks all other routes
- `UserDetailsServiceImpl` — loads `User` by username for Spring Security
- BCrypt password hashing (strength 12)
- All subsequent modules depend on `@AuthenticationPrincipal UserDetails` being resolvable

## Capabilities

### New Capabilities

- `user-registration`: Register a new user account with username + password; returns JWT on success
- `user-login`: Authenticate existing user with username + password; returns JWT on success
- `jwt-security`: JWT token generation, validation, and per-request filter chain; protects all non-auth routes

### Modified Capabilities

(none — no existing specs change)

## Impact

- **New files**: `User`, `UserRepository`, `AuthController`, `AuthService`, `AuthServiceImpl`, `UserDetailsServiceImpl`, `JwtTokenProvider`, `JwtAuthFilter`, `SecurityConfig`
- **New tests**: `AuthServiceTest` (unit), `AuthControllerTest` (integration), `JwtTokenProviderTest` (unit)
- **Dependency**: `spring-boot-starter-security` + `jjwt-api/impl/jackson` already in `pom.xml` — no new dependencies
- **All future modules** depend on this change being complete: `@AuthenticationPrincipal` is unusable until the security filter chain is wired
