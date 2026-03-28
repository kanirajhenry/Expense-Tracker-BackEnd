## ADDED Requirements

### Requirement: All non-auth routes require a valid JWT

The system SHALL reject requests to `/api/**` (except `/api/auth/**`) that do not carry a valid `Authorization: Bearer <token>` header.

#### Scenario: Valid token grants access

- **WHEN** a request is made to `/api/budgets` with `Authorization: Bearer <valid-jwt>`
- **THEN** the system processes the request and responds with the appropriate data (not 401)
- **THEN** `SecurityContextHolder` contains an `Authentication` with `principal.username` matching the token subject

#### Scenario: Missing token returns 401

- **WHEN** a request is made to `/api/budgets` with no `Authorization` header
- **THEN** the system responds `401 Unauthorized`
- **THEN** no business logic is executed

#### Scenario: Expired token returns 401

- **WHEN** a request is made with an `Authorization: Bearer <expired-jwt>`
- **THEN** the system responds `401 Unauthorized`

#### Scenario: Tampered token returns 401

- **WHEN** a request is made with a JWT whose signature has been altered
- **THEN** the system responds `401 Unauthorized`

### Requirement: Auth endpoints are publicly accessible

The system SHALL allow unauthenticated access to `/api/auth/register` and `/api/auth/login`.

#### Scenario: Register without token succeeds

- **WHEN** `POST /api/auth/register` is called with no `Authorization` header
- **THEN** the system does NOT return 401 (it processes the registration normally)

#### Scenario: Login without token succeeds

- **WHEN** `POST /api/auth/login` is called with no `Authorization` header
- **THEN** the system does NOT return 401 (it processes the login normally)

### Requirement: JWT token contains correct claims

The system SHALL issue tokens with `sub` (username), `iat` (issued-at), and `exp` (expiry) claims. The token SHALL be signed with HS256 using the secret from `jwt.secret` property.

#### Scenario: Token subject matches registered username

- **WHEN** a JWT is issued for user `"kani"`
- **THEN** `JwtTokenProvider.extractUsername(token)` returns `"kani"`

#### Scenario: Token expiry respects configured duration

- **WHEN** `jwt.expiration=86400000` (24 hours in ms)
- **THEN** the issued token expires approximately 24 hours from issuance
- **THEN** `JwtTokenProvider.isTokenValid()` returns `false` after expiry
